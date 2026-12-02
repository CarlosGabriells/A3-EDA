package compras.dominio;

import compras.estruturas.ListaEncadeada;
import compras.estruturas.PilhaEncadeada;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class ListaCompras {
    private static final Pattern MARCAS_DIACRITICAS = Pattern.compile("\\p{M}+");

    private final ListaEncadeada<Produto> produtos = new ListaEncadeada<>();
    private final PilhaEncadeada<Movimentacao> movimentacoes = new PilhaEncadeada<>();
    private long proximoCodigo = 1;
    private long proximaMovimentacao = 1;

    private record Movimentacao(Produto produto, Produto.Estado anterior, MovimentoInfo info) {}

    public record Resumo(BigDecimal estimado, BigDecimal gasto, BigDecimal pendente) {}

    public record MovimentoInfo(long sequencia, String tipo, long codigo, String produto, int quantidade) {}

    public Produto cadastrar(String nome, int quantidade, BigDecimal preco) {
        Produto produto = new Produto(proximoCodigo, nome, quantidade, preco);
        produtos.adicionar(produto);
        proximoCodigo++;
        return produto;
    }

    public Produto localizar(long codigo) {
        for (Produto produto : produtos) {
            if (produto.codigo() == codigo) {
                return produto;
            }
        }
        throw new IllegalArgumentException("Produto não encontrado.");
    }

    public int buscarPorNome(String termo, Consumer<Produto> exibir) {
        String busca = normalizar(termo.strip());
        if (busca.isBlank()) {
            throw new IllegalArgumentException("Informe parte do nome do produto.");
        }

        return exibirSe(produto -> normalizar(produto.nome()).contains(busca), exibir);
    }

    public int exibirSe(Predicate<Produto> filtro, Consumer<Produto> exibir) {
        int encontrados = 0;
        for (Produto produto : produtos) {
            if (filtro.test(produto)) {
                exibir.accept(produto);
                encontrados++;
            }
        }
        return encontrados;
    }

    public Produto atualizarPlanejamento(long codigo, int quantidade, BigDecimal preco) {
        Produto produto = localizar(codigo);
        produto.atualizarPlanejamento(quantidade, preco);
        return produto;
    }

    public Produto definirEstoqueMinimo(long codigo, int quantidade) {
        Produto produto = localizar(codigo);
        produto.definirEstoqueMinimo(quantidade);
        return produto;
    }

    public Produto registrarCompra(long codigo, int quantidade, BigDecimal precoPago) {
        Produto produto = localizar(codigo);
        return registrarCompra(produto, quantidade, precoPago);
    }

    public Produto registrarCompraTotal(long codigo, BigDecimal precoPago) {
        Produto produto = localizar(codigo);
        return registrarCompra(produto, produto.quantidadePendente(), precoPago);
    }

    private Produto registrarCompra(Produto produto, int quantidade, BigDecimal precoPago) {
        return movimentar(produto, produto.estadoAposCompra(quantidade, precoPago), "Compra", quantidade);
    }

    public Produto registrarEntrada(long codigo, int quantidade) {
        Produto produto = localizar(codigo);
        return movimentar(produto, produto.estadoAposEntrada(quantidade), "Entrada", quantidade);
    }

    public Produto registrarConsumo(long codigo, int quantidade) {
        Produto produto = localizar(codigo);
        return movimentar(produto, produto.estadoAposConsumo(quantidade), "Saída", quantidade);
    }

    private Produto movimentar(Produto produto, Produto.Estado novoEstado, String tipo, int quantidade) {
        // Só chega à pilha um estado validado. O nó guarda o produto para desfazer em O(1).
        MovimentoInfo info = new MovimentoInfo(proximaMovimentacao++, tipo, produto.codigo(), produto.nome(), quantidade);
        movimentacoes.empilhar(new Movimentacao(produto, produto.estado(), info));
        produto.aplicar(novoEstado);
        return produto;
    }

    public Produto desfazerUltimaMovimentacao() {
        Movimentacao movimento = movimentacoes.desempilhar()
                .orElseThrow(() -> new IllegalArgumentException("Nenhuma movimentação para desfazer."));
        movimento.produto().aplicar(movimento.anterior());
        return movimento.produto();
    }

    public void visitarMovimentacoes(Consumer<MovimentoInfo> visitante) {
        movimentacoes.percorrer(movimento -> visitante.accept(movimento.info()));
    }

    public Resumo resumir() {
        BigDecimal estimado = BigDecimal.ZERO.setScale(2);
        BigDecimal gasto = BigDecimal.ZERO.setScale(2);
        BigDecimal pendente = BigDecimal.ZERO.setScale(2);

        // Recalcula os totais em uma passagem a partir do estado de cada item.
        for (Produto produto : produtos) {
            estimado = estimado.add(produto.valorEstimado());
            gasto = gasto.add(produto.valorGasto());
            pendente = pendente.add(produto.valorPendente());
        }
        return new Resumo(estimado, gasto, pendente);
    }

    private static String normalizar(String texto) {
        String decomposto = Normalizer.normalize(texto, Normalizer.Form.NFD);
        return MARCAS_DIACRITICAS.matcher(decomposto).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
