# Painel A3

## 0. Pesquisa e referências

- Auditoria da tela existente: tema escuro roxo com vários tons de violeta, cartões uniformes, hierarquia baixa entre superfícies e uma introdução que cadastrava todos os produtos de uma vez.
- WCAG 2.2: manter contraste mínimo de 4,5:1 para texto normal e foco claramente visível; rótulos e texto acompanham cores de estado.
- Material Design: separar superfícies por luminosidade e reservar cores semânticas para ações e estados.
- Nielsen Norman Group e beUI: usar animação breve para comunicar uma mudança real; respeitar movimento reduzido. A lista usa entrada incremental e revela o novo ponteiro do antigo último nó.
- Referências consultadas: [WCAG 2.2](https://www.w3.org/TR/WCAG22/), [Material Design — color roles](https://m3.material.io/styles/color/the-color-system), [NN/g — animation in UX](https://www.nngroup.com/articles/animation-purpose-ux/), [beUI motion patterns](https://beui.dev/docs/motion-patterns).

## 1. Direção visual

Painel de operação de farmácia com tema escuro neutro e verde mineral, tema claro opcional, uma fotografia editorial própria e âmbar reservado para reposição. As superfícies ficam progressivamente mais claras para separar fundo, cartões e elementos interativos. A demonstração orienta o olhar para cada mudança de estoque.

## 2. Tokens

- Escuro: fundo `#101513`, superfície `#191f1c`, superfície elevada `#222a26`, texto `#f1f5f2`, secundário `#b0bcb4`, contorno `#37443c`.
- Claro: fundo `#f3f6f2`, superfície `#ffffff`, superfície elevada `#e9f0e9`, texto `#17231b`, secundário `#526256`, contorno `#d5dfd6`.
- Ação: verde mineral `#82d9b3` no escuro e `#176c4a` no claro. Êxito usa a mesma família; reposição usa âmbar `#f0c47f`; erro usa vermelho acessível.
- Tipografia de sistema, números tabulares, títulos com espaçamento mais fechado. Corpo com altura de linha confortável e largura limitada.
- Espaçamento base de 4 px, painéis entre 16–24 px, controles com alvo mínimo de 40 px, raio 10 px nos controles e 16 px nos painéis.

## 3. Layout e rolagem

A página controla a rolagem vertical dentro de um limite de 1380 px. Resumo da farmácia vem antes da área operacional. Produtos ocupam a coluna principal; demonstração das estruturas acompanha o conteúdo em painel adjacente no desktop e empilha no celular. Nenhuma coluna fixa impede o acesso aos controles.

## 4. Componentes e estados

- Abertura com fotografia, mensagem concisa e chamadas para iniciar o guia ou cadastrar produto.
- Indicadores com totais e hierarquia numérica, sem colocar cada métrica em uma torre excessiva.
- Produto mostra quantidade do plano, estoque atual, progresso e necessidade de reposição por texto e cor.
- Nó da lista tem os campos `dado` e `próximo`; o último exibe explicitamente `null`. No início da demonstração, cada cadastro é uma operação separada.
- Pilha identifica topo e base. O comando desfazer acompanha o registro mais recente.
- Foco de teclado com contorno de alto contraste, estados hover e pressionado e feedback de erro adjacente ao formulário.

## 5. Movimento e acessibilidade

- Inserção de nó: fade curto mais deslocamento de 8 px. A ligação do nó anterior atualiza junto; duração máxima de 450 ms. A animação mostra a causa e o resultado, sem repetir movimento decorativo.
- Remoção da pilha: fade e deslocamento no eixo Y. Animações usam `transform` e `opacity` e não bloqueiam interação.
- `prefers-reduced-motion` elimina deslocamentos, mantendo a ordem e a informação visível.
- Controles têm área mínima de 40 px, foco visível, mensagens claras e estados que não dependem exclusivamente de cor. A demonstração pode avançar manualmente ou em reprodução automática.
- Nos slides, as sequências didáticas usam etapas espaçadas em cerca de 1,3 s e transições de até 950 ms. O modo automático espera 9 s nos slides comuns e 18 s nos comparativos.
- No gráfico de Big O, dois marcadores avançam de `n = 3` para `n = 100`: `O(1)` mantém o nível e `O(n)` sobe. A animação dura 2,6 s; com movimento reduzido, os marcadores aparecem diretamente no estado final.
- O movimento revela apenas a etapa que ensina: busca destaca cada nó; inserção faz o nó novo chegar pela cauda; desfazer retira o topo e revela o estado anterior. Os comparativos percorrem a lista, contrastam índice conhecido com busca por código e mostram LIFO versus FIFO.
- Com movimento reduzido, os slides mostram diretamente o estado final de cada demonstração e mantêm todas as explicações textuais. Não há movimento decorativo contínuo.
- O catálogo beUI não pôde ser consultado nesta sessão por falha de resolução DNS. O comparativo usa animação sequencial própria, em CSS/WAAPI, sem adicionar dependência externa.

## 6. Referência de composição

A imagem original foi gerada para o tema de farmácia. A organização list-detail e o painel lateral preservam os padrões de composição existentes, enquanto a paleta e a hierarquia são ajustadas para reduzir o peso do roxo e facilitar a leitura prolongada.
