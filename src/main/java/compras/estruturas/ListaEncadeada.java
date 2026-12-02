package compras.estruturas;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;

// Uma referência por nó basta para o percurso para a frente. A busca visita os nós em sequência.
public final class ListaEncadeada<T> implements Iterable<T> {
    private No<T> primeiro;
    private No<T> ultimo;

    private static final class No<T> {
        final T valor;
        No<T> proximo;

        No(T valor) {
            this.valor = valor;
        }
    }

    public void adicionar(T valor) {
        No<T> novo = new No<>(Objects.requireNonNull(valor));
        if (primeiro == null) {
            primeiro = novo;
        } else {
            ultimo.proximo = novo;
        }
        // A referência ao último nó permite inserir em O(1).
        ultimo = novo;
    }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<>() {
            private No<T> atual = primeiro;

            @Override
            public boolean hasNext() {
                return atual != null;
            }

            @Override
            public T next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                T valor = atual.valor;
                atual = atual.proximo;
                return valor;
            }
        };
    }
}
