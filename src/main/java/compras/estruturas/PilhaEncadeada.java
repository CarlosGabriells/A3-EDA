package compras.estruturas;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

// LIFO permite desfazer a operação mais recente. Uma fila começaria pela mais antiga.
public final class PilhaEncadeada<T> {
    private No<T> topo;

    private record No<T>(T valor, No<T> abaixo) {}

    public void empilhar(T valor) {
        topo = new No<>(Objects.requireNonNull(valor), topo);
    }

    public Optional<T> desempilhar() {
        if (topo == null) {
            return Optional.empty();
        }
        T valor = topo.valor();
        topo = topo.abaixo();
        return Optional.of(valor);
    }

    public void percorrer(Consumer<? super T> visitante) {
        for (No<T> atual = topo; atual != null; atual = atual.abaixo()) {
            visitante.accept(atual.valor());
        }
    }
}
