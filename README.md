# A3 — Compras e estoque de farmácia

Projeto de Estruturas de Dados e Análise de Algoritmos. O sistema simula compras e controle de estoque de uma farmácia. As interfaces web e de terminal usam as mesmas regras. Cada execução começa com uma única lista vazia e mantém os dados em memória.

## Executar com Java 25 e Maven

Execute na pasta que contém o `pom.xml`. Use um JDK 25 ou superior para compilar e executar. Confira as versões com `mvn -v` e `java -version`.

```sh
mvn clean package
java -jar target/lista-de-compras-1.0.0.jar
```

O comando `package` roda os testes antes de gerar o JAR. Para rodar apenas os testes, use `mvn test`.

Para abrir o painel web:

```sh
java -jar target/lista-de-compras-1.0.0.jar --web
```

Acesse [127.0.0.1:8080](http://127.0.0.1:8080/). Com a lista vazia, clique em **Ver demonstração passo a passo** para executar cada operação e comparar os valores de antes e depois. **Carregar exemplo pronto** abre diretamente com uma compra parcial de curativos e uma compra completa de soro fisiológico. O servidor roda no computador local e pode ser encerrado com `Ctrl+C`.

Se o Maven mostrar um JDK compatível e `java -version` mostrar Java 17, alinhe os dois. Neste Mac, que tem OpenJDK instalado via Homebrew:

```sh
export JAVA_HOME="$(brew --prefix openjdk)/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
java -version
java -jar target/lista-de-compras-1.0.0.jar
```

## Estrutura de pastas

```text
.
├── pom.xml
├── README.md
└── src/
    ├── main/java/compras/
    │   ├── app/         Menu, entrada de dados e servidor web
    │   ├── dominio/     Produtos, compras e estoque
    │   └── estruturas/ Lista e pilha encadeadas
    ├── main/resources/painel/
    │                   HTML, CSS, JavaScript e imagens
    └── test/java/compras/
        ├── app/         Testes pelo menu
        └── dominio/     Testes das regras de negócio
```

A pasta `target/` é gerada pelo Maven e contém o JAR, as classes compiladas e os relatórios dos testes. Use `tree -I target` para ver a árvore do código.

## Estruturas de dados

A **lista simplesmente encadeada** segue o modelo da Aula 03. Cada nó guarda um produto e aponta para o próximo. A lista guarda as referências ao primeiro e ao último nó para percorrer e inserir na ordem de cadastro. Busca, resumo e consulta de estoque leem os mesmos produtos.

```text
primeiro
   ↓
[ Curativo ] → [ Soro ] → [ Algodão ] → null
                               ↑
                             último
```

| Estrutura | Vantagem | Limitação neste projeto |
| --- | --- | --- |
| Lista simplesmente encadeada | Mantém a ordem de cadastro, permite procurar qualquer item e tem uma referência de encadeamento por nó. | A busca é sequencial. |
| Lista duplamente encadeada | Permite percorrer nos dois sentidos e facilita a remoção de um nó já localizado. | Usa uma referência adicional por nó. O programa percorre os produtos para a frente. |
| Pilha encadeada | Acesso direto à última movimentação (LIFO), na ordem em que ela precisa ser desfeita. | Conserva um nó para cada movimentação que ainda pode ser desfeita. |
| Fila | Acesso direto ao primeiro item inserido (FIFO), útil para atendimento por ordem de chegada. | Para desfazer, pegaria primeiro a movimentação mais antiga. |

A **pilha encadeada** segue o modelo da Aula 04. Cada compra, entrada avulsa ou saída guarda no topo uma referência ao produto e seu estado anterior. **Desfazer última movimentação** retira esse nó e restaura o estoque, a quantidade comprada e o gasto. O painel lê os nós da pilha do topo para baixo para desenhá-los na tela.

```text
topo
  ↓
[Saída de curativo] → [Compra de soro] → [Compra de curativo] → null
```

Considerando `n` produtos, cadastrar no fim custa **O(1)**. Buscar, listar e calcular o resumo percorre até `n` nós, com custo **O(n)** em número de produtos. Registrar uma movimentação também custa **O(n)** por causa da busca por código. Empilhar e desfazer custam **O(1)** em número de nós. A memória é **O(n + m)** para `n` produtos e `m` movimentações disponíveis para desfazer.

## Como as compras e os valores funcionam

- Cada produto ganha um código. A busca por nome aceita trechos e ignora acentos e diferenças entre maiúsculas e minúsculas.
- Uma compra informa a quantidade e o preço unitário pago. A opção de compra total registra todas as unidades pendentes do produto. A quantidade comprada nunca ultrapassa a planejada.
- A estimativa do plano é a soma de `quantidade planejada × preço estimado`. A estimativa do que falta usa apenas as unidades pendentes. O gasto soma os valores reais de cada compra, usando o preço pago em cada operação.
- A edição do planejamento atualiza as estimativas sem recalcular compras anteriores. A nova quantidade deve cobrir as unidades já adquiridas.
- O resumo percorre a mesma lista para exibir comprados e pendentes. Um produto parcialmente comprado aparece nas duas seções.
- Compras aumentam o saldo do estoque. A entrada avulsa acrescenta unidades existentes e a saída retira até o saldo disponível. Essas duas operações de estoque preservam as quantidades do plano e o gasto.
- Na opção **13**, defina o estoque mínimo de cada produto. O padrão é zero. Na opção **9**, o aviso de reposição mostra quantas unidades faltam para alcançar o mínimo. O aviso é calculado a partir do saldo atual e serve como sugestão para planejar as compras.
- Desfazer uma compra restaura também a quantidade pendente e o valor gasto. Desfazer uma movimentação preserva edições posteriores do planejamento.

## Roteiro de demonstração

### Slides animados

Abra [A3-Slides-Animados.html](A3-Slides-Animados.html) em um navegador. O arquivo funciona sem servidor. Use as setas do teclado para avançar ou voltar, **Repetir animação** nos slides interativos e **Auto** para deixar os slides rodando. No slide **3**, veja quatro estados da lista: vazia, com curativo, com soro e com algodão. O slide explica os campos `DADO` e `PRÓXIMO` e mostra o último nó apontando para `null`. No slide **4**, acompanhe a busca sequencial. Nos slides **6 a 8**, veja a entrada de um bloco, a mudança de topo e a remoção da compra de soro. O [PDF](A3-Apresentacao-Farmacia.pdf) contém a mesma sequência de 11 slides, com o novo diagrama estático no slide 3.

### Reprodução automática

Para deixar a demonstração rodando durante a apresentação, compile o JAR e inicie uma sessão separada na porta 8081:

```sh
mvn clean package
java -Dcompras.demo=true -Dcompras.porta=8081 -jar target/lista-de-compras-1.0.0.jar --web
```

Abra [127.0.0.1:8081](http://127.0.0.1:8081/) em uma aba. O painel abre em tema escuro. Use **Tema claro** no cabeçalho para alternar. A demonstração tem 18 etapas, com 8,5 segundos por etapa, e volta à lista vazia para repetir o exemplo. Use **Pausar**, **Retomar** ou avance manualmente. Com a preferência por movimento reduzido ativa, o exemplo começa pausado. O reinício automático só atua no processo de demonstração.

O guia começa vazio e adiciona curativo, soro e algodão separadamente. Em cada inserção, o nó novo aparece no fim e o painel explica como o campo `próximo` muda; o último nó aponta para `null`. Depois, define os mínimos, demonstra compras, consumo e desfazer, e cadastra gaze estéril para mostrar uma entrada, uma compra, uma saída e a restauração do saldo. Compare as unidades pendentes, o estoque, o aviso de reposição, o gasto e o topo da pilha nos quadros de cada etapa.

Na apresentação, use os slides para explicar a lista e a pilha. Depois, passe para o painel para mostrar o efeito das operações. Nos slides 6 a 8, a sequência da pilha acompanha as compras de curativo e soro.

### Reprodução manual

Para ensaiar, clique em **Ver demonstração passo a passo**. O guia começa com a lista vazia, cadastra três produtos e aplica cada compra, saída e desfazer quando você avança. Os destaques mostram as mudanças no plano de compras, no estoque, no gasto e no topo da pilha. As operações usam o mesmo estado do painel.

Para começar no ponto mostrado no slide de demonstração, clique em **Carregar exemplo pronto**. O painel abre com três produtos e duas compras registradas:

1. Busque por `algodao`. O resultado mostra o Algodão, código 3. No diagrama da lista, siga Curativo, Soro e Algodão.
2. Confira o resumo do exemplo. O plano soma **R$ 105,90**, o gasto está em **R$ 37,10** e o restante estimado vale **R$ 69,30**.
3. Em **Ações** de Curativo adesivo, registre a saída de 1 unidade. O estoque cai de 2 para 1, a sugestão de reposição passa de 1 para 2, e a saída aparece no topo da pilha.
4. Clique em **Desfazer última movimentação**. O estoque de Curativo volta a 2 e a compra de Soro volta ao topo.
5. Clique em **Desfazer** novamente. O Soro volta a ter 3 unidades pendentes e estoque zero. O gasto cai para **R$ 22,40** e o restante estimado sobe para **R$ 84,90**.
6. Encerre e reabra o programa. A lista, os saldos e a pilha começam vazios.

No terminal, use a opção **1** para cadastrar Curativo adesivo (5 × R$ 10,50), Soro fisiológico (3 × R$ 5,20) e Algodão (2 × R$ 18,90). Use **6** para comprar 2 curativos a R$ 11,20 e **7** para comprar todo o soro a R$ 4,90 por unidade. Defina o mínimo do curativo em 3 na opção **13** e repita o fluxo pelas opções **8**, **9**, **11** e **12**.

Referências da disciplina. Avaliação A3, seções 1 a 6. EDA Aula 03, listas encadeadas. EDA Aulas 04 a 06, pilhas, filas e listas duplas.
