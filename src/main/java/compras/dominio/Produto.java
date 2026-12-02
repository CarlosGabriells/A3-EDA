package compras.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Produto {
    private final long codigo;
    private final String nome;
    private int quantidadePlanejada;
    private BigDecimal precoEstimado;
    private int estoqueMinimo;
    private Estado estado = new Estado(0, BigDecimal.ZERO.setScale(2), 0);

    // O desfazer restaura os contadores da movimentação. O estoque mínimo e o plano são configurações.
    record Estado(int compradas, BigDecimal gasto, int estoque) {}

    Produto(long codigo, String nome, int quantidade, BigDecimal preco) {
        this.codigo = codigo;
        this.nome = nome.strip();
        if (this.nome.isEmpty()) {
            throw new IllegalArgumentException("Informe o nome do produto.");
        }
        atualizarPlanejamento(quantidade, preco);
    }

    void atualizarPlanejamento(int quantidade, BigDecimal preco) {
        if (quantidade <= 0 || quantidade < quantidadeComprada()) {
            throw new IllegalArgumentException(
                    "A quantidade planejada deve ser positiva e cobrir as unidades já compradas.");
        }
        BigDecimal precoValidado = validarPreco(preco);
        quantidadePlanejada = quantidade;
        precoEstimado = precoValidado;
    }

    void definirEstoqueMinimo(int quantidade) {
        if (quantidade < 0) {
            throw new IllegalArgumentException("O estoque mínimo deve ser maior ou igual a zero.");
        }
        estoqueMinimo = quantidade;
    }

    Estado estadoAposCompra(int quantidade, BigDecimal precoPago) {
        if (quantidadePendente() == 0) {
            throw new IllegalArgumentException("Todas as unidades deste produto já foram compradas.");
        }
        if (quantidade <= 0 || quantidade > quantidadePendente()) {
            throw new IllegalArgumentException(
                    "Informe uma quantidade entre 1 e " + quantidadePendente() + ".");
        }

        // A compra usa o preço pago nesta operação. As anteriores já compõem o acumulado.
        BigDecimal subtotal = validarPreco(precoPago).multiply(BigDecimal.valueOf(quantidade));
        return new Estado(quantidadeComprada() + quantidade, valorGasto().add(subtotal),
                estoqueAposEntrada(quantidade));
    }

    Estado estadoAposEntrada(int quantidade) {
        return new Estado(quantidadeComprada(), valorGasto(), estoqueAposEntrada(quantidade));
    }

    Estado estadoAposConsumo(int quantidade) {
        validarQuantidadeDeEstoque(quantidade);
        if (quantidade > estoque()) {
            throw new IllegalArgumentException("Estoque insuficiente. Saldo disponível: " + estoque() + ".");
        }
        return new Estado(quantidadeComprada(), valorGasto(), estoque() - quantidade);
    }

    private int estoqueAposEntrada(int quantidade) {
        validarQuantidadeDeEstoque(quantidade);
        if (quantidade > Integer.MAX_VALUE - estoque()) {
            throw new IllegalArgumentException("A entrada ultrapassa o limite de unidades em estoque.");
        }
        return estoque() + quantidade;
    }

    private static void validarQuantidadeDeEstoque(int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("Informe uma quantidade de estoque maior que zero.");
        }
    }

    Estado estado() {
        return estado;
    }

    void aplicar(Estado novoEstado) {
        estado = novoEstado;
    }

    private static BigDecimal validarPreco(BigDecimal preco) {
        if (preco == null || preco.signum() < 0) {
            throw new IllegalArgumentException("O preço deve ser maior ou igual a zero.");
        }
        try {
            return preco.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException erro) {
            throw new IllegalArgumentException("Informe o preço em reais e centavos.", erro);
        }
    }

    public long codigo() {
        return codigo;
    }

    public String nome() {
        return nome;
    }

    public int quantidadePlanejada() {
        return quantidadePlanejada;
    }

    public int quantidadeComprada() {
        return estado.compradas();
    }

    public int quantidadePendente() {
        return quantidadePlanejada - quantidadeComprada();
    }

    public BigDecimal precoEstimado() {
        return precoEstimado;
    }

    public BigDecimal valorEstimado() {
        return precoEstimado.multiply(BigDecimal.valueOf(quantidadePlanejada));
    }

    public BigDecimal valorPendente() {
        return precoEstimado.multiply(BigDecimal.valueOf(quantidadePendente()));
    }

    public BigDecimal valorGasto() {
        return estado.gasto();
    }

    public int estoque() {
        return estado.estoque();
    }

    public int estoqueMinimo() {
        return estoqueMinimo;
    }

    public int unidadesParaRepor() {
        return Math.max(0, estoqueMinimo() - estoque());
    }
}
