package compras.app;

import compras.dominio.ListaCompras;
import compras.dominio.Produto;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class ConsoleCompras {
    private static final String MENU = """

            Farmácia | Compras e estoque
            1. Cadastrar produto
            2. Listar todos os produtos
            3. Buscar por nome
            4. Consultar por código
            5. Atualizar planejamento
            6. Registrar compra por quantidade
            7. Comprar todas as unidades pendentes de um produto
            8. Ver unidades compradas, pendentes e totais

            Estoque
            9. Consultar saldos e avisos de reposição
            10. Registrar entrada avulsa
            11. Registrar saída de estoque
            12. Desfazer última movimentação
            13. Definir estoque mínimo

            0. Sair""";
    private static final Pattern PRECO = Pattern.compile("[0-9]+([.,][0-9]{1,2})?");

    private final ListaCompras lista = new ListaCompras();
    private final NumberFormat moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private final Scanner entrada;
    private final PrintStream saida;

    ConsoleCompras(Scanner entrada, PrintStream saida) {
        this.entrada = entrada;
        this.saida = saida;
    }

    public static void main(String... argumentos) throws java.io.IOException {
        if (argumentos.length == 1 && "--web".equals(argumentos[0])) {
            PainelCompras.iniciar();
            return;
        }
        new ConsoleCompras(new Scanner(System.in, StandardCharsets.UTF_8), System.out).executar();
    }

    void executar() {
        try {
            while (true) {
                saida.println(MENU);
                String opcao = ler("Opção");
                if (opcao.equals("0")) {
                    break;
                }
                try {
                    executarOpcao(opcao);
                } catch (IllegalArgumentException erro) {
                    saida.println("Erro: " + erro.getMessage());
                }
            }
        } catch (NoSuchElementException fimDaEntrada) {
            saida.println();
        }
        saida.println("Lista encerrada.");
    }

    private void executarOpcao(String opcao) {
        switch (opcao) {
            case "1" -> {
                Produto produto = lista.cadastrar(ler("Nome"), lerQuantidade("Quantidade planejada"),
                        lerPreco("Preço unitário estimado (R$)"));
                saida.printf("Produto cadastrado com código %d.%n", produto.codigo());
            }
            case "2" -> listar("Produtos cadastrados", produto -> true);
            case "3" -> {
                if (lista.buscarPorNome(ler("Parte do nome"), this::exibirProduto) == 0) {
                    saida.println("Nenhum produto encontrado.");
                }
            }
            case "4" -> exibirProduto(lista.localizar(lerCodigo()));
            case "5" -> {
                Produto produto = lista.atualizarPlanejamento(lerCodigo(), lerQuantidade("Nova quantidade planejada"),
                        lerPreco("Novo preço unitário estimado (R$)"));
                saida.println("Planejamento atualizado.");
                exibirProduto(produto);
            }
            case "6" -> {
                Produto produto = lista.registrarCompra(lerCodigo(), lerQuantidade("Quantidade comprada"),
                        lerPreco("Preço unitário pago (R$)"));
                saida.println("Compra registrada.");
                exibirProduto(produto);
            }
            case "7" -> {
                Produto produto = lista.registrarCompraTotal(lerCodigo(), lerPreco("Preço unitário pago (R$)"));
                saida.println("Compra registrada.");
                exibirProduto(produto);
            }
            case "8" -> exibirResumo();
            case "9" -> exibirEstoque();
            case "10" -> {
                Produto produto = lista.registrarEntrada(lerCodigo(), lerQuantidade("Quantidade recebida"));
                saida.println("Entrada registrada.");
                exibirSaldo(produto);
            }
            case "11" -> {
                Produto produto = lista.registrarConsumo(lerCodigo(), lerQuantidade("Quantidade retirada"));
                saida.println("Saída registrada.");
                exibirSaldo(produto);
            }
            case "12" -> {
                Produto produto = lista.desfazerUltimaMovimentacao();
                saida.println("Movimentação desfeita.");
                exibirProduto(produto);
            }
            case "13" -> {
                Produto produto = lista.definirEstoqueMinimo(lerCodigo(), lerQuantidade("Estoque mínimo"));
                saida.println("Estoque mínimo atualizado.");
                exibirSaldo(produto);
            }
            default -> saida.println("Opção inválida.");
        }
    }

    private void exibirResumo() {
        // Uma compra parcial faz o mesmo produto aparecer nos dois recortes da lista.
        listar("Produtos com unidades compradas", produto -> produto.quantidadeComprada() > 0);
        listar("Produtos com unidades pendentes", produto -> produto.quantidadePendente() > 0);

        ListaCompras.Resumo resumo = lista.resumir();
        saida.printf("%nEstimativa do plano: %s%n", moeda.format(resumo.estimado()));
        saida.printf("Valor gasto: %s%n", moeda.format(resumo.gasto()));
        saida.printf("Estimativa do que falta: %s%n", moeda.format(resumo.pendente()));
    }

    private void listar(String titulo, Predicate<Produto> filtro) {
        saida.println();
        saida.println(titulo);
        if (lista.exibirSe(filtro, this::exibirProduto) == 0) {
            saida.println("Nenhum produto.");
        }
    }

    private void exibirEstoque() {
        saida.println("\nSaldos de estoque");
        if (lista.exibirSe(produto -> true, this::exibirSaldo) == 0) {
            saida.println("Nenhum produto.");
        }
    }

    private void exibirSaldo(Produto produto) {
        saida.printf("#%d %s | estoque %d un. | mínimo %d un.",
                produto.codigo(), produto.nome(), produto.estoque(), produto.estoqueMinimo());
        int unidadesParaRepor = produto.unidadesParaRepor();
        if (unidadesParaRepor > 0) {
            saida.printf(" | repor %d un.", unidadesParaRepor);
        }
        saida.println();
    }

    private void exibirProduto(Produto produto) {
        saida.printf("#%d %s | planejadas %d, compradas %d, pendentes %d | estoque %d un.%n",
                produto.codigo(), produto.nome(), produto.quantidadePlanejada(),
                produto.quantidadeComprada(), produto.quantidadePendente(), produto.estoque());
        saida.printf("   Unitário estimado %s | plano %s | gasto %s | falta estimada %s%n",
                moeda.format(produto.precoEstimado()), moeda.format(produto.valorEstimado()),
                moeda.format(produto.valorGasto()), moeda.format(produto.valorPendente()));
    }

    private long lerCodigo() {
        try {
            return Long.parseLong(ler("Código do produto"));
        } catch (NumberFormatException erro) {
            throw new IllegalArgumentException("Informe um código numérico.", erro);
        }
    }

    private int lerQuantidade(String pergunta) {
        try {
            return Integer.parseInt(ler(pergunta));
        } catch (NumberFormatException erro) {
            throw new IllegalArgumentException("Informe uma quantidade inteira válida.", erro);
        }
    }

    private BigDecimal lerPreco(String pergunta) {
        String texto = ler(pergunta);
        if (!PRECO.matcher(texto).matches()) {
            throw new IllegalArgumentException("Informe um preço como 12,50 ou 12.50, sem separador de milhar.");
        }
        return new BigDecimal(texto.replace(',', '.'));
    }

    private String ler(String pergunta) {
        saida.print(pergunta + ": ");
        saida.flush();
        return entrada.nextLine().strip();
    }
}
