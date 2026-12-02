package compras.app;

import compras.dominio.ListaCompras;
import compras.dominio.Produto;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;
import java.util.StringTokenizer;

final class PainelCompras {
    private static final String JSON = "application/json; charset=utf-8";
    private static final int LIMITE_FORMULARIO = 4096;

    private final boolean demonstracao;
    private ListaCompras lista = new ListaCompras();

    private PainelCompras(boolean demonstracao) {
        this.demonstracao = demonstracao;
    }

    static void iniciar() throws IOException {
        int porta = Integer.getInteger("compras.porta", 8080);
        HttpServer servidor = criarServidor(porta);
        servidor.start();
        System.out.printf("Painel de compras em http://127.0.0.1:%d/%n", servidor.getAddress().getPort());
    }

    static HttpServer criarServidor(int porta) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", porta), 0);
        PainelCompras painel = new PainelCompras(Boolean.getBoolean("compras.demo"));
        servidor.createContext("/", painel::atender);
        return servidor;
    }

    private void atender(HttpExchange troca) throws IOException {
        try (troca) {
            troca.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            troca.getResponseHeaders().set("Cache-Control", "no-store");
            troca.getResponseHeaders().set("Content-Security-Policy",
                    "default-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'");
            String caminho = troca.getRequestURI().getPath();
            if (caminho.startsWith("/api/")) {
                atenderApi(troca, caminho);
                return;
            }

            if (!troca.getRequestMethod().equals("GET")) {
                responder(troca, 405, "text/plain; charset=utf-8", "Método não permitido.");
                return;
            }
            switch (caminho) {
                case "/" -> servir(troca, "index.html", "text/html; charset=utf-8");
                case "/painel.css" -> servir(troca, "painel.css", "text/css; charset=utf-8");
                case "/painel.js" -> servir(troca, "painel.js", "text/javascript; charset=utf-8");
                case "/farmacia.jpg" -> servir(troca, "farmacia.jpg", "image/jpeg");
                default -> responder(troca, 404, "text/plain; charset=utf-8", "Página não encontrada.");
            }
        }
    }

    // Cada alteração e sua leitura de volta usam a mesma sessão em memória.
    private synchronized void atenderApi(HttpExchange troca, String caminho) throws IOException {
        String metodo = troca.getRequestMethod();
        if (caminho.equals("/api/estado") && metodo.equals("GET")) {
            responder(troca, 200, JSON, estado(null));
            return;
        }
        if (!metodo.equals("POST")) {
            responder(troca, 405, JSON, erro("Método não permitido."));
            return;
        }
        if (!"compras-a3".equals(troca.getRequestHeaders().getFirst("X-Painel"))) {
            responder(troca, 403, JSON, erro("Envie a operação pelo painel."));
            return;
        }

        byte[] dados = troca.getRequestBody().readNBytes(LIMITE_FORMULARIO + 1);
        if (dados.length > LIMITE_FORMULARIO) {
            responder(troca, 413, JSON, erro("Formulário muito grande."));
            return;
        }
        try {
            Formulario campos = new Formulario(new String(dados, StandardCharsets.UTF_8));
            Produto produto = executar(caminho, campos);
            responder(troca, 200, JSON, estado(produto));
        } catch (IllegalArgumentException erro) {
            responder(troca, 400, JSON, erro(erro.getMessage()));
        }
    }

    private Produto executar(String caminho, Formulario campos) {
        return switch (caminho) {
            case "/api/cadastrar" -> lista.cadastrar(campos.ler("nome"), campos.quantidade(), campos.preco());
            case "/api/planejar" -> lista.atualizarPlanejamento(campos.codigo(), campos.quantidade(), campos.preco());
            case "/api/comprar" -> lista.registrarCompra(campos.codigo(), campos.quantidade(), campos.preco());
            case "/api/comprar-tudo" -> lista.registrarCompraTotal(campos.codigo(), campos.preco());
            case "/api/entrada" -> lista.registrarEntrada(campos.codigo(), campos.quantidade());
            case "/api/saida" -> lista.registrarConsumo(campos.codigo(), campos.quantidade());
            case "/api/minimo" -> lista.definirEstoqueMinimo(campos.codigo(), campos.quantidade());
            case "/api/desfazer" -> lista.desfazerUltimaMovimentacao();
            case "/api/exemplo" -> carregarExemplo();
            case "/api/preparar-exemplo" -> prepararExemplo().curativo();
            case "/api/reiniciar-demo" -> reiniciarDemonstracao();
            default -> throw new IllegalArgumentException("Operação desconhecida.");
        };
    }

    private Produto reiniciarDemonstracao() {
        if (!demonstracao) {
            throw new IllegalArgumentException("O reinício está disponível no modo de demonstração.");
        }
        lista = new ListaCompras();
        return null;
    }

    private Produto carregarExemplo() {
        ProdutosExemplo produtos = prepararExemplo();
        lista.registrarCompra(produtos.curativo().codigo(), 2, new BigDecimal("11.20"));
        lista.registrarCompraTotal(produtos.soro().codigo(), new BigDecimal("4.90"));
        return produtos.curativo();
    }

    private record ProdutosExemplo(Produto curativo, Produto soro) {}

    private ProdutosExemplo prepararExemplo() {
        if (lista.exibirSe(produto -> true, produto -> {}) > 0) {
            throw new IllegalArgumentException("O exemplo pode ser carregado com a lista vazia.");
        }
        Produto primeiro = lista.cadastrar("Curativo adesivo", 5, new BigDecimal("10.50"));
        Produto segundo = lista.cadastrar("Soro fisiológico", 3, new BigDecimal("5.20"));
        Produto terceiro = lista.cadastrar("Algodão", 2, new BigDecimal("18.90"));
        lista.definirEstoqueMinimo(primeiro.codigo(), 3);
        lista.definirEstoqueMinimo(segundo.codigo(), 2);
        lista.definirEstoqueMinimo(terceiro.codigo(), 1);
        return new ProdutosExemplo(primeiro, segundo);
    }

    private String estado(Produto alterado) {
        ListaCompras.Resumo resumo = lista.resumir();
        StringJoiner produtos = new StringJoiner(",", "[", "]");
        lista.exibirSe(produto -> true, produto -> produtos.add(jsonProduto(produto)));
        StringJoiner movimentos = new StringJoiner(",", "[", "]");
        lista.visitarMovimentacoes(movimento -> movimentos.add("""
                {"sequencia":"%d","tipo":%s,"codigo":"%d","produto":%s,"quantidade":%d}""".formatted(
                movimento.sequencia(), jsonTexto(movimento.tipo()), movimento.codigo(),
                jsonTexto(movimento.produto()), movimento.quantidade())));
        return """
                {"demo":%s,"produtos":%s,"movimentos":%s,"estimado":"%s","gasto":"%s","pendente":"%s","alterado":%s}
                """.formatted(demonstracao, produtos, movimentos, resumo.estimado().toPlainString(), resumo.gasto().toPlainString(),
                resumo.pendente().toPlainString(), alterado == null ? "null" : jsonTexto(Long.toString(alterado.codigo())));
    }

    private static String jsonProduto(Produto produto) {
        return """
                {"codigo":"%d","nome":%s,"planejada":%d,"comprada":%d,"pendente":%d,"estoque":%d,"minimo":%d,
                "repor":%d,"preco":"%s","gasto":"%s"}""".formatted(
                produto.codigo(), jsonTexto(produto.nome()), produto.quantidadePlanejada(), produto.quantidadeComprada(),
                produto.quantidadePendente(), produto.estoque(), produto.estoqueMinimo(), produto.unidadesParaRepor(),
                produto.precoEstimado().toPlainString(), produto.valorGasto().toPlainString());
    }

    private static String erro(String mensagem) {
        return "{\"erro\":" + jsonTexto(mensagem) + "}";
    }

    private static String jsonTexto(String valor) {
        StringBuilder json = new StringBuilder("\"");
        for (int indice = 0; indice < valor.length(); indice++) {
            char caractere = valor.charAt(indice);
            if (caractere == '"' || caractere == '\\') {
                json.append('\\').append(caractere);
            } else if (caractere < ' ') {
                json.append("\\u%04x".formatted((int) caractere));
            } else {
                json.append(caractere);
            }
        }
        return json.append('"').toString();
    }

    private static void servir(HttpExchange troca, String arquivo, String tipo) throws IOException {
        try (var entrada = PainelCompras.class.getResourceAsStream("/painel/" + arquivo)) {
            if (entrada == null) {
                responder(troca, 404, "text/plain; charset=utf-8", "Arquivo não encontrado.");
            } else {
                responder(troca, 200, tipo, entrada.readAllBytes());
            }
        }
    }

    private static void responder(HttpExchange troca, int codigo, String tipo, String corpo) throws IOException {
        responder(troca, codigo, tipo, corpo.getBytes(StandardCharsets.UTF_8));
    }

    private static void responder(HttpExchange troca, int codigo, String tipo, byte[] corpo) throws IOException {
        troca.getResponseHeaders().set("Content-Type", tipo);
        troca.sendResponseHeaders(codigo, corpo.length);
        troca.getResponseBody().write(corpo);
    }

    private record Formulario(String corpo) {
        String ler(String chave) {
            StringTokenizer campos = new StringTokenizer(corpo, "&");
            while (campos.hasMoreTokens()) {
                String campo = campos.nextToken();
                int separador = campo.indexOf('=');
                if (separador >= 0 && campo.substring(0, separador).equals(chave)) {
                    return URLDecoder.decode(campo.substring(separador + 1), StandardCharsets.UTF_8).strip();
                }
            }
            throw new IllegalArgumentException("Campo obrigatório: " + chave + ".");
        }

        long codigo() {
            try {
                return Long.parseLong(ler("codigo"));
            } catch (NumberFormatException erro) {
                throw new IllegalArgumentException("Informe um código numérico.", erro);
            }
        }

        int quantidade() {
            try {
                return Integer.parseInt(ler("quantidade"));
            } catch (NumberFormatException erro) {
                throw new IllegalArgumentException("Informe uma quantidade inteira válida.", erro);
            }
        }

        BigDecimal preco() {
            String texto = ler("preco");
            if (!texto.matches("[0-9]+([.,][0-9]{1,2})?")) {
                throw new IllegalArgumentException("Informe um preço como 12,50 ou 12.50.");
            }
            return new BigDecimal(texto.replace(',', '.'));
        }
    }
}
