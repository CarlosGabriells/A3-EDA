package compras.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.StringJoiner;

import org.junit.jupiter.api.Test;

class ListaComprasTest {
    private final ListaCompras lista = new ListaCompras();

    @Test
    void comecaComUmaListaVaziaEmCadaInstancia() {
        lista.cadastrar("Curativo", 3, dinheiro("10.50"));

        ListaCompras outraExecucao = new ListaCompras();
        assertResumo(outraExecucao, "0.00", "0.00", "0.00");
        assertThrows(IllegalArgumentException.class, () -> outraExecucao.localizar(1));
        assertEquals(1L, outraExecucao.cadastrar("Algodão", 1, dinheiro("18.90")).codigo());
    }

    @Test
    void cadastraNoFimELocalizaQualquerNoPeloCodigo() {
        lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        lista.cadastrar("Soro", 2, dinheiro("5.20"));
        lista.cadastrar("Algodão", 1, dinheiro("18.90"));

        StringJoiner nomes = new StringJoiner(", ");
        assertEquals(3, lista.exibirSe(produto -> true, produto -> nomes.add(produto.nome())));
        assertEquals("Curativo, Soro, Algodão", nomes.toString());
        assertEquals("Curativo", lista.localizar(1).nome());
        assertEquals("Soro", lista.localizar(2).nome());
        assertEquals("Algodão", lista.localizar(3).nome());
        assertThrows(IllegalArgumentException.class, () -> lista.localizar(4));
        assertResumo(lista, "60.80", "0.00", "60.80");
    }

    @Test
    void buscaTrechosIgnorandoAcentosEMaiusculas() {
        lista.cadastrar("Algodão", 1, dinheiro("18.90"));
        lista.cadastrar("Soro", 2, dinheiro("5.20"));
        lista.cadastrar("Algodão em rolo", 1, dinheiro("22.00"));

        StringJoiner encontrados = new StringJoiner(", ");
        assertEquals(2, lista.buscarPorNome("  ALGODAO ", produto -> encontrados.add(produto.nome())));
        assertEquals("Algodão, Algodão em rolo", encontrados.toString());
        assertEquals(0, lista.buscarPorNome("esparadrapo", produto -> encontrados.add(produto.nome())));
        assertThrows(IllegalArgumentException.class, () -> lista.buscarPorNome(" ", produto -> {}));
    }

    @Test
    void somaComprasParciaisETotaisComPrecosDiferentes() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        Produto soro = lista.cadastrar("Soro", 2, dinheiro("5.20"));
        lista.cadastrar("Algodão", 1, dinheiro("18.90"));

        lista.registrarCompra(curativo.codigo(), 1, dinheiro("11.20"));
        assertEquals(1, curativo.quantidadeComprada());
        assertEquals(2, curativo.quantidadePendente());
        assertResumo(lista, "60.80", "11.20", "50.30");

        lista.registrarCompraTotal(soro.codigo(), dinheiro("4.90"));
        assertEquals(0, soro.quantidadePendente());
        assertResumo(lista, "60.80", "21.00", "39.90");

        lista.registrarCompraTotal(curativo.codigo(), dinheiro("10.80"));
        assertEquals(3, curativo.quantidadeComprada());
        assertEquals(dinheiro("32.80"), curativo.valorGasto());
        assertResumo(lista, "60.80", "42.60", "18.90");
    }

    @Test
    void compraInvalidaMantemOEstadoAnterior() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        long codigo = curativo.codigo();
        lista.registrarCompra(codigo, 1, dinheiro("11.20"));

        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompra(codigo, 3, dinheiro("1.00")));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompra(codigo, 0, dinheiro("1.00")));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompra(codigo, -1, dinheiro("1.00")));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompra(codigo, 1, dinheiro("-1.00")));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompraTotal(codigo, dinheiro("1.999")));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompra(999, 1, dinheiro("1.00")));

        assertEquals(1, curativo.quantidadeComprada());
        assertResumo(lista, "31.50", "11.20", "21.00");

        lista.registrarCompraTotal(codigo, dinheiro("10.50"));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompraTotal(codigo, dinheiro("10.50")));
        assertResumo(lista, "31.50", "32.20", "0.00");
    }

    @Test
    void atualizaPlanoSemAlterarOGasto() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        long codigo = curativo.codigo();
        lista.registrarCompra(codigo, 2, dinheiro("11.20"));

        assertThrows(IllegalArgumentException.class,
                () -> lista.atualizarPlanejamento(codigo, 1, dinheiro("10.00")));
        assertThrows(IllegalArgumentException.class,
                () -> lista.atualizarPlanejamento(codigo, 4, dinheiro("10.001")));
        assertResumo(lista, "31.50", "22.40", "10.50");

        lista.atualizarPlanejamento(codigo, 4, dinheiro("10.00"));
        assertEquals(2, curativo.quantidadePendente());
        assertResumo(lista, "40.00", "22.40", "20.00");
    }

    @Test
    void cadastroInvalidoNaoConsomeCodigoEAceitaItemGratuito() {
        assertThrows(IllegalArgumentException.class, () -> lista.cadastrar(" ", 1, dinheiro("2.00")));
        assertThrows(IllegalArgumentException.class, () -> lista.cadastrar("Gaze", 0, dinheiro("2.00")));
        assertThrows(IllegalArgumentException.class, () -> lista.cadastrar("Gaze", 1, dinheiro("-2.00")));

        Produto amostra = lista.cadastrar("Amostra", 1, dinheiro("0"));
        assertEquals(1L, amostra.codigo());
        lista.registrarCompraTotal(amostra.codigo(), dinheiro("0"));
        assertEquals(1, amostra.quantidadeComprada());
        assertResumo(lista, "0.00", "0.00", "0.00");
    }

    @Test
    void comprasAbastecemEstoqueEConsumoPreservaTotais() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        lista.registrarEntrada(curativo.codigo(), 2);
        assertEquals(2, curativo.estoque());
        assertResumo(lista, "31.50", "0.00", "31.50");

        lista.registrarCompra(curativo.codigo(), 1, dinheiro("11.20"));
        assertEquals(3, curativo.estoque());
        lista.registrarCompraTotal(curativo.codigo(), dinheiro("10.80"));
        assertEquals(5, curativo.estoque());

        lista.registrarConsumo(curativo.codigo(), 5);
        assertEquals(0, curativo.estoque());
        assertEquals(3, curativo.quantidadeComprada());
        assertResumo(lista, "31.50", "32.80", "0.00");
    }

    @Test
    void desfazMovimentacoesEmOrdemInversaMesmoEntreProdutos() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        Produto soro = lista.cadastrar("Soro", 2, dinheiro("5.20"));
        lista.registrarEntrada(curativo.codigo(), 2);
        lista.registrarCompra(curativo.codigo(), 1, dinheiro("11.20"));
        lista.registrarCompraTotal(soro.codigo(), dinheiro("4.90"));
        lista.registrarConsumo(curativo.codigo(), 2);

        assertEquals(curativo, lista.desfazerUltimaMovimentacao());
        assertEquals(3, curativo.estoque());
        assertResumo(lista, "41.90", "21.00", "21.00");

        assertEquals(soro, lista.desfazerUltimaMovimentacao());
        assertEquals(0, soro.estoque());
        assertEquals(0, soro.quantidadeComprada());
        assertResumo(lista, "41.90", "11.20", "31.40");

        assertEquals(curativo, lista.desfazerUltimaMovimentacao());
        assertEquals(2, curativo.estoque());
        assertEquals(0, curativo.quantidadeComprada());
        assertResumo(lista, "41.90", "0.00", "41.90");

        assertEquals(curativo, lista.desfazerUltimaMovimentacao());
        assertEquals(0, curativo.estoque());
        assertThrows(IllegalArgumentException.class, lista::desfazerUltimaMovimentacao);
    }

    @Test
    void desfazerCompraPreservaOPlanejamentoEditadoDepois() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        lista.registrarCompraTotal(curativo.codigo(), dinheiro("11.20"));
        lista.atualizarPlanejamento(curativo.codigo(), 5, dinheiro("12.30"));

        lista.desfazerUltimaMovimentacao();

        assertEquals(0, curativo.estoque());
        assertEquals(5, curativo.quantidadePendente());
        assertResumo(lista, "61.50", "0.00", "61.50");
    }

    @Test
    void movimentacaoInvalidaPreservaOEstoqueEOTopoDaPilha() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        long codigo = curativo.codigo();
        lista.registrarEntrada(codigo, Integer.MAX_VALUE);

        assertThrows(IllegalArgumentException.class, () -> lista.registrarEntrada(codigo, 1));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarCompra(codigo, 1, dinheiro("11.20")));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarConsumo(codigo, -1));
        assertThrows(IllegalArgumentException.class, () -> lista.registrarEntrada(codigo, 0));
        assertEquals(Integer.MAX_VALUE, curativo.estoque());
        assertResumo(lista, "31.50", "0.00", "31.50");

        lista.desfazerUltimaMovimentacao();
        assertEquals(0, curativo.estoque());
        assertThrows(IllegalArgumentException.class, () -> lista.registrarConsumo(codigo, 1));
        assertThrows(IllegalArgumentException.class, lista::desfazerUltimaMovimentacao);
    }

    @Test
    void calculaReposicaoPeloSaldoAtualEPreservaOMinimoAoDesfazer() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        long codigo = curativo.codigo();
        assertEquals(0, curativo.unidadesParaRepor());

        lista.definirEstoqueMinimo(codigo, 3);
        assertEquals(3, curativo.unidadesParaRepor());
        lista.registrarCompra(codigo, 2, dinheiro("11.20"));
        assertEquals(1, curativo.unidadesParaRepor());
        lista.registrarEntrada(codigo, 1);
        assertEquals(0, curativo.unidadesParaRepor());

        lista.registrarConsumo(codigo, 2);
        assertEquals(2, curativo.unidadesParaRepor());
        lista.definirEstoqueMinimo(codigo, 4);
        lista.desfazerUltimaMovimentacao();
        assertEquals(4, curativo.estoqueMinimo());
        assertEquals(3, curativo.estoque());
        assertEquals(1, curativo.unidadesParaRepor());
        assertResumo(lista, "31.50", "22.40", "10.50");
    }

    @Test
    void minimoNegativoPreservaConfiguracaoEZeroDesativaAviso() {
        Produto algodao = lista.cadastrar("Algodão", 1, dinheiro("18.90"));
        lista.definirEstoqueMinimo(algodao.codigo(), 2);
        assertThrows(IllegalArgumentException.class, () -> lista.definirEstoqueMinimo(algodao.codigo(), -1));
        assertEquals(2, algodao.unidadesParaRepor());

        lista.definirEstoqueMinimo(algodao.codigo(), 0);
        assertEquals(0, algodao.unidadesParaRepor());
        assertEquals(0, algodao.estoque());
    }

    @Test
    void painelLeOsMovimentosDoTopoSemRemoverDaPilha() {
        Produto curativo = lista.cadastrar("Curativo", 3, dinheiro("10.50"));
        lista.registrarCompra(curativo.codigo(), 2, dinheiro("11.20"));
        lista.registrarConsumo(curativo.codigo(), 1);

        StringJoiner movimentos = new StringJoiner(", ");
        lista.visitarMovimentacoes(movimento -> movimentos.add(movimento.tipo() + " " + movimento.quantidade()));
        assertEquals("Saída 1, Compra 2", movimentos.toString());

        assertEquals(curativo, lista.desfazerUltimaMovimentacao());
        assertEquals(2, curativo.estoque());
        StringJoiner depois = new StringJoiner(", ");
        lista.visitarMovimentacoes(movimento -> depois.add(movimento.tipo()));
        assertEquals("Compra", depois.toString());
    }

    private static void assertResumo(ListaCompras lista, String estimado, String gasto, String pendente) {
        assertEquals(new ListaCompras.Resumo(dinheiro(estimado), dinheiro(gasto), dinheiro(pendente)), lista.resumir());
    }

    private static BigDecimal dinheiro(String valor) {
        return new BigDecimal(valor);
    }
}
