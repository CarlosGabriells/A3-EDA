package compras.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

import org.junit.jupiter.api.Test;

class ConsoleComprasTest {
    @Test
    void executaFluxoDeCadastroBuscaCompraEResumoPeloMenu() {
        String saida = executar("""
                1
                Algodão
                3
                10,50
                3
                algodao
                4
                999
                6
                1
                1
                11.20
                8
                7
                1
                10,80
                8
                0
                """);

        assertTrue(saida.contains("Produto cadastrado com código 1."), saida);
        assertTrue(saida.contains("Parte do nome: #1 Algodão"), saida);
        assertTrue(saida.contains("Erro: Produto não encontrado."), saida);
        assertTrue(saida.contains("compradas 1, pendentes 2"), saida);
        assertTrue(saida.contains("Valor gasto: R$ 11,20"), saida);
        assertTrue(saida.contains("Estimativa do que falta: R$ 21,00"), saida);
        assertTrue(saida.contains("compradas 3, pendentes 0"), saida);
        assertTrue(saida.contains("Valor gasto: R$ 32,80"), saida);
        assertTrue(saida.contains("Estimativa do que falta: R$ 0,00"), saida);
        assertTrue(saida.contains("Lista encerrada."), saida);
    }

    @Test
    void aceitaNovaOpcaoAposErroDeDigitacao() {
        String saida = executar("""
                1
                Curativo
                3
                10,555
                8
                0
                """);

        assertTrue(saida.contains("Informe um preço como 12,50 ou 12.50"), saida);
        assertFalse(saida.contains("Produto cadastrado com código"), saida);
        assertTrue(saida.contains("Estimativa do plano: R$ 0,00"), saida);
    }

    @Test
    void terminaAoAcabarAEntradaNoMeioDeUmaOperacao() {
        String saida = executar("1\nCurativo\n");

        assertFalse(saida.contains("Produto cadastrado com código"), saida);
        assertTrue(saida.contains("Lista encerrada."), saida);
    }

    @Test
    void consultaMovimentaEDesfazEstoquePeloMenu() {
        String saida = executar("""
                1
                Algodão
                2
                10,50
                7
                1
                11,50
                10
                1
                3
                11
                1
                4
                11
                1
                2
                12
                9
                0
                """);

        assertTrue(saida.contains("compradas 2, pendentes 0 | estoque 2 un."), saida);
        assertTrue(saida.contains("Entrada registrada.\n#1 Algodão | estoque 5 un."), saida);
        assertTrue(saida.contains("Saída registrada.\n#1 Algodão | estoque 1 un."), saida);
        assertTrue(saida.contains("Estoque insuficiente. Saldo disponível: 1."), saida);
        assertTrue(saida.contains("Movimentação desfeita.\n#1 Algodão | planejadas 2, compradas 2, pendentes 0"
                + " | estoque 5 un."), saida);
        assertTrue(saida.contains("Saldos de estoque\n#1 Algodão | estoque 5 un."), saida);
    }

    @Test
    void consultaAvisoDeReposicaoEAtingeOMinimoPeloMenu() {
        String saida = executar("""
                1
                Curativo
                5
                15
                13
                1
                3
                9
                6
                1
                3
                15
                9
                0
                """);

        assertTrue(saida.contains("Estoque mínimo atualizado."), saida);
        assertTrue(saida.contains("Saldos de estoque\n#1 Curativo | estoque 0 un. | mínimo 3 un. | repor 3 un.\n"), saida);
        assertTrue(saida.contains("Saldos de estoque\n#1 Curativo | estoque 3 un. | mínimo 3 un.\n"), saida);
    }

    private static String executar(String texto) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (Scanner entrada = new Scanner(texto);
                PrintStream saida = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            new ConsoleCompras(entrada, saida).executar();
        }
        return buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n")
                .replace('\u00A0', ' ').replace('\u202F', ' ');
    }
}
