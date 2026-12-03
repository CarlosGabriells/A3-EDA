# Farmácia: compras e estoque

Projeto da A3 de Estruturas de Dados e Análise de Algoritmos. Simula cadastro de produtos, planejamento de compras, estoque, gastos e desfazer movimentações.

Os dados ficam em memória durante a execução. O projeto não usa banco de dados; ao fechar o programa, o estado é reiniciado.

## Requisitos

- Java 25 ou superior
- Maven

## Executar

Na pasta do projeto:

```sh
mvn clean package
java -jar target/lista-de-compras-1.0.0.jar
```

Para abrir o painel web:

```sh
java -jar target/lista-de-compras-1.0.0.jar --web
```

Depois, acesse http://localhost:8080. No painel, **Ver demonstração passo a passo** inicia o roteiro interativo. **Carregar exemplo pronto** abre dados de exemplo.

Para repetir automaticamente a demonstração do painel, use:

```sh
java -Dcompras.demo=true -Dcompras.porta=8081 -jar target/lista-de-compras-1.0.0.jar --web
```

Nesse modo, acesse http://localhost:8081. Encerre o servidor com `Ctrl+C`.

## Por que essas estruturas?

A lista encadeada foi escolhida para praticar nós e referências, manter a ordem de cadastro e inserir no fim em `O(1)` usando a cauda. A busca segue sequencialmente e custa `O(n)`. Um `ArrayList` também acrescenta ao fim em `O(1)` amortizado, usa menos referências e permite acesso por índice em `O(1)`, então pode ser melhor para uso geral. Um `HashMap` encontra um produto pelo código em `O(1)` em média; seria uma boa evolução se as buscas fossem frequentes.

A pilha corresponde ao botão **Desfazer**: a última movimentação registrada deve ser a primeira removida (LIFO). Uma fila remove primeiro a mais antiga (FIFO), portanto não serve para essa operação. `ArrayDeque` também funciona como pilha e costuma ser a opção prática mais simples; a pilha encadeada própria deixa visíveis os nós e o ponteiro do topo, como pede o objetivo didático da A3.

No código atual, registrar compra, entrada ou saída custa `O(n)` por causa da busca do produto; empilhar o histórico custa `O(1)`. Em um catálogo maior, um mapa poderia acelerar buscas e a lista poderia continuar mantendo a ordem de exibição.

## Testes

```sh
mvn test
```

## Apresentação

Os dois arquivos ficam na raiz do repositório e têm 17 slides. O slide 9 explica o cálculo da reposição de estoque. O slide 11 anima o crescimento de `O(1)` e `O(n)`. Os slides 15 e 16 comparam lista, vetor, mapa, pilha, `ArrayDeque` e fila. O slide 17 encerra com agradecimento. Os links são relativos ao projeto e funcionam após cloná-lo:

- [Slides animados](./A3-Slides-Animados.html)
- [Apresentação em PDF](./A3-Apresentacao-Farmacia.pdf)

Abra o HTML em um navegador. Use as setas para avançar e voltar, **Repetir animação** para rever os diagramas e **Auto** para reproduzir os slides automaticamente.
