"use strict";

const porId = id => document.getElementById(id);
const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const editor = porId("editor");
const estruturas = porId("estruturas");
const painelDeTrabalho = estruturas.parentElement;
const formulario = porId("formulario");
const campoQuantidade = porId("quantidade");
const campoPreco = porId("preco");

const operacoes = {
    cadastrar: { titulo: "Novo produto", quantidade: "Quantidade planejada", preco: "Preço unitário estimado (R$)", mensagem: "Produto cadastrado." },
    planejar: { titulo: "Atualizar planejamento", quantidade: "Quantidade planejada", preco: "Preço unitário estimado (R$)", mensagem: "Planejamento atualizado." },
    comprar: { titulo: "Registrar compra", quantidade: "Quantidade comprada", preco: "Preço unitário pago (R$)", mensagem: "Compra registrada. O gasto e o estoque foram atualizados." },
    "comprar-tudo": { titulo: "Comprar todo o restante", preco: "Preço unitário pago (R$)", mensagem: "Compra registrada para todas as unidades pendentes." },
    entrada: { titulo: "Registrar entrada", quantidade: "Quantidade recebida", mensagem: "Entrada adicionada ao estoque." },
    saida: { titulo: "Registrar saída", quantidade: "Quantidade retirada", mensagem: "Saída registrada no estoque." },
    minimo: { titulo: "Definir estoque mínimo", quantidade: "Quantidade mínima", mensagem: "Estoque mínimo atualizado." },
};

const filtros = {
    todos: () => true,
    pendentes: produto => produto.pendente > 0,
    adquiridos: produto => produto.comprada > 0,
    repor: produto => produto.repor > 0,
};

let estado = null;
let produtoAtual = null;
let acao = "cadastrar";
let filtro = "todos";
let enviando = false;
let etapaGuia = -1;
let pausado = false;
let timerGuia;
const INTERVALO_GUIA = 8500;

const roteiroGuia = [
    { titulo: "A farmácia começa vazia", texto: "Vamos montar a lista de compras em tempo real. Cada clique cadastra um produto e cria um nó novo no fim da lista.", botao: "Adicionar curativo adesivo", rota: "cadastrar", dados: { nome: "Curativo adesivo", quantidade: 5, preco: "10.50" }, lista: ["Primeiro nó", "O curativo é o primeiro dado da lista. O campo próximo vale null, porque ainda não existe outro nó."] },
    { titulo: "O soro é ligado ao curativo", texto: "O soro entra depois do curativo. A ordem dos nós acompanha a ordem em que os produtos foram cadastrados.", botao: "Adicionar soro fisiológico", rota: "cadastrar", dados: { nome: "Soro fisiológico", quantidade: 3, preco: "5.20" }, foco: 1, lista: ["A lista ganhou um nó", "O próximo do curativo agora aponta para o soro. Como o soro é o último, o próximo dele continua null."] },
    { titulo: "O algodão fecha a lista", texto: "Mais um cadastro acrescenta o algodão ao fim, sem mover curativo ou soro.", botao: "Adicionar algodão", rota: "cadastrar", dados: { nome: "Algodão", quantidade: 2, preco: "18.90" }, foco: 2, lista: ["A ligação foi atualizada", "O próximo do soro passa a apontar para o algodão. O algodão termina a lista com próximo = null."] },
    { titulo: "Definir o mínimo do curativo", texto: "O estoque mínimo avisa quando é hora de comprar. Configurá-lo não muda a lista nem cria uma movimentação.", botao: "Definir mínimo de 3", rota: "minimo", produto: 0, dados: { quantidade: 3 } },
    { titulo: "Definir o mínimo do soro", texto: "O mínimo de 2 unidades é uma referência de reposição. Os três nós continuam na mesma ordem.", botao: "Definir mínimo de 2", rota: "minimo", produto: 1, dados: { quantidade: 2 } },
    { titulo: "Definir o mínimo do algodão", texto: "O algodão terá mínimo de 1 unidade. Nenhum desses parâmetros é uma compra ou entrada de estoque.", botao: "Definir mínimo de 1", rota: "minimo", produto: 2, dados: { quantidade: 1 } },
    { titulo: "Os produtos entraram no plano", texto: "O plano pede 5 curativos a R$ 10,50 cada. Como nenhuma compra ocorreu, o estoque e o gasto continuam zerados.", botao: "Comprar 2 curativos", rota: "comprar", produto: 0, dados: { quantidade: 2, preco: "11.20" } },
    { titulo: "A compra foi parcial", texto: "Entraram 2 curativos a R$ 11,20 cada. Ainda faltam 3, e a compra de curativo virou o topo da pilha.", botao: "Comprar todo o soro", rota: "comprar-tudo", produto: 1, dados: { preco: "4.90" } },
    { titulo: "O soro virou o novo topo", texto: "As 3 unidades de soro custaram R$ 14,70. O gasto total chegou a R$ 37,10 e as duas compras ficaram na pilha.", foco: 1, botao: "Retirar 1 curativo", rota: "saida", produto: 0, dados: { quantidade: 1 } },
    { titulo: "A saída alterou o estoque", texto: "O saldo do curativo caiu para 1. A farmácia quer manter pelo menos 3, então o painel sugere repor 2. O gasto continua igual.", botao: "Desfazer a saída", rota: "desfazer" },
    { titulo: "A pilha voltou ao topo anterior", texto: "O curativo voltou a ter 2 unidades. A compra de soro reapareceu no topo e pode ser desfeita agora.", botao: "Desfazer a compra de soro", rota: "desfazer" },
    { titulo: "O soro voltou a ficar pendente", texto: "A pilha removeu a compra de soro e restaurou o saldo e o gasto anteriores. A compra de curativo continua registrada.", foco: 1, botao: "Cadastrar gaze estéril", rota: "cadastrar", dados: { nome: "Gaze estéril", quantidade: 4, preco: "8.00" } },
    { titulo: "A gaze entra no fim da lista", texto: "O plano ganhou 4 unidades de gaze a R$ 8,00 cada. O cadastro cria um nó na lista, mas a pilha continua igual porque ainda não houve movimentação de estoque.", foco: 3, botao: "Definir mínimo de 3", rota: "minimo", produto: 3, dados: { quantidade: 3 } },
    { titulo: "O mínimo revela a falta de gaze", texto: "A quantidade mínima é uma referência de reposição. Com saldo zero e mínimo de 3, faltam 3 unidades. Configurar o mínimo não entra na pilha.", foco: 3, botao: "Dar entrada em 2 gazes", rota: "entrada", produto: 3, dados: { quantidade: 2 } },
    { titulo: "Uma entrada abastece sem gerar gasto", texto: "As 2 gazes já estavam disponíveis e entraram no estoque. O saldo subiu para 2, mas o gasto segue em R$ 22,40 e o plano ainda tem 4 gazes pendentes.", foco: 3, botao: "Comprar 1 gaze", rota: "comprar", produto: 3, dados: { quantidade: 1, preco: "8.50" } },
    { titulo: "A compra alcança o estoque mínimo", texto: "Mais 1 gaze a R$ 8,50 leva o saldo a 3 e o gasto a R$ 30,90. O aviso de reposição some. A compra também reduz as gazes pendentes de 4 para 3.", foco: 3, botao: "Retirar 2 gazes", rota: "saida", produto: 3, dados: { quantidade: 2 } },
    { titulo: "O consumo reabre o aviso", texto: "Com a saída de 2 gazes, o saldo passa de 3 para 1 e a reposição volta a indicar 2. O gasto e as quantidades do plano permanecem iguais.", foco: 3, botao: "Desfazer a saída da gaze", rota: "desfazer" },
    { titulo: "Desfazer restaura o estoque", texto: "O bloco da saída deixa a pilha. O saldo volta para 3, a falta de gaze desaparece e a compra de gaze reassume o topo.", foco: 3, botao: "Concluir demonstração" },
];

function elemento(tag, classe, texto) {
    const no = document.createElement(tag);
    if (classe) no.className = classe;
    if (texto !== undefined) no.textContent = texto;
    return no;
}

function mensagem(texto, erro = false) {
    const feedback = porId("feedback");
    feedback.textContent = texto;
    feedback.classList.toggle("erro", erro);
    feedback.hidden = !texto;
}

function erroNoFormulario(texto) {
    const aviso = porId("erro-formulario");
    aviso.textContent = texto;
    aviso.hidden = !texto;
}

async function requisitar(caminho, dados) {
    let resposta;
    try {
        resposta = await fetch("/api/" + caminho, dados ? {
            method: "POST",
            headers: { "X-Painel": "compras-a3" },
            body: new URLSearchParams(dados),
        } : {});
    } catch {
        throw new Error("Sem conexão com o painel Java. Confira se o servidor local está em execução.");
    }
    const resultado = await resposta.json();
    if (!resposta.ok) throw new Error(resultado.erro);
    return resultado;
}

function normalizar(texto) {
    return texto.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim();
}

function desenharProduto(produto, alterado) {
    const linha = elemento("article", produto.codigo === alterado ? "produto atualizado" : "produto");
    linha.id = "produto-" + produto.codigo;
    const identidade = elemento("div", "produto-identidade");
    const icone = elemento("span", "produto-icone", produto.nome[0].toUpperCase());
    icone.setAttribute("aria-hidden", "true");
    const nome = elemento("div");
    nome.append(elemento("h3", "", produto.nome), elemento("small", "", "#" + produto.codigo + " · " + moeda.format(produto.preco) + " estim./un."));
    identidade.append(icone, nome);

    const progresso = elemento("div", "progresso");
    const barra = elemento("progress");
    barra.max = produto.planejada;
    barra.value = produto.comprada;
    barra.setAttribute("aria-label", "Unidades compradas de " + produto.nome);
    progresso.append(elemento("small", "", produto.comprada + " de " + produto.planejada + " compradas"), barra);
    const saldo = elemento("div");
    const textoSaldo = elemento("small", "", produto.estoque + " em estoque");
    saldo.append(textoSaldo);
    if (produto.repor > 0) {
        saldo.append(elemento("br"), elemento("small", "repor", "Repor " + produto.repor));
    }

    const botao = elemento("button", "botao simples produto-acao", "Ações");
    botao.type = "button";
    botao.disabled = etapaGuia >= 0;
    botao.dataset.produto = produto.codigo;
    botao.setAttribute("aria-label", "Ações de " + produto.nome);
    botao.addEventListener("click", () => abrirEditor(produto));
    linha.append(identidade, progresso, saldo, botao);
    return linha;
}

function desenharProdutos(alterado = null) {
    if (!estado) return;
    const busca = normalizar(porId("busca").value);
    const produtos = estado.produtos.filter(produto => {
        return filtros[filtro](produto)
            && (normalizar(produto.nome).includes(busca) || ("#" + produto.codigo).includes(busca));
    });
    const lista = porId("lista-produtos");
    porId("contagem").textContent = produtos.length + (produtos.length === 1 ? " produto" : " produtos");
    if (!produtos.length) {
        lista.replaceChildren(elemento("p", "vazio", estado.produtos.length
            ? "Nenhum produto corresponde à busca ou ao filtro."
            : "Cadastre um produto ou carregue o exemplo para começar."));
        return;
    }
    lista.replaceChildren(...produtos.map(produto => desenharProduto(produto, alterado)));
}

function animarSaida(visual, no, caixa, caixaVisual) {
    const copia = no.cloneNode(true);
    copia.classList.add("pilha-saindo");
    copia.setAttribute("aria-hidden", "true");
    copia.style.top = (caixa.top - caixaVisual.top) + "px";
    visual.append(copia);
    const movimento = copia.animate([
        { opacity: 1, transform: "translateY(0)" },
        { opacity: 0, transform: "translateY(-30px)" },
    ], { duration: 440, easing: "ease-in" });
    movimento.onfinish = () => copia.remove();
    movimento.oncancel = () => copia.remove();
}

function desenharPilha(pilhaMudou) {
    const visual = porId("visual-pilha");
    const pilha = porId("pilha");
    const animar = pilhaMudou && !matchMedia("(prefers-reduced-motion: reduce)").matches;
    const anteriores = new Map();
    if (animar) {
        for (const no of pilha.children) {
            anteriores.set(no.dataset.movimento, { no, caixa: no.getBoundingClientRect() });
        }
    }
    const caixaVisual = visual.getBoundingClientRect();
    const sequencias = new Set(estado.movimentos.map(movimento => movimento.sequencia));
    if (animar) {
        const antigoTopo = anteriores.values().next().value;
        if (antigoTopo && !sequencias.has(antigoTopo.no.dataset.movimento)) {
            animarSaida(visual, antigoTopo.no, antigoTopo.caixa, caixaVisual);
        }
    }
    pilha.replaceChildren(...estado.movimentos.map((movimento, indice) => {
        const no = elemento("li", "bloco-pilha");
        no.dataset.movimento = movimento.sequencia;
        if (indice === 0) no.append(elemento("span", "etiqueta-topo", "TOPO"));
        const dados = elemento("div", "conteudo-pilha");
        dados.append(elemento("strong", "", movimento.tipo + " de " + movimento.produto),
            elemento("span", "", movimento.quantidade + " un."));
        no.append(dados);
        return no;
    }));
    porId("base-pilha").hidden = estado.movimentos.length === 0;
    porId("pilha-vazia").hidden = estado.movimentos.length > 0;

    if (animar) {
        for (const no of pilha.children) {
            const anterior = anteriores.get(no.dataset.movimento);
            const distancia = anterior ? anterior.caixa.top - no.getBoundingClientRect().top : -26;
            if (distancia || !anterior) {
                no.animate([
                    { transform: "translateY(" + distancia + "px)", opacity: anterior ? 1 : 0 },
                    { transform: "translateY(0)", opacity: 1 },
                ], { duration: 450, delay: anterior ? 0 : 90, easing: "ease-out" });
            }
        }
    }
}

function desenharEstruturas(alterado, pilhaMudou) {
    const lista = porId("nos");
    const codigosAnteriores = new Set(Array.from(lista.children, no => no.dataset.codigo));
    const caudaAnterior = lista.lastElementChild?.dataset.codigo;
    const produtoNovo = estado.produtos.some(produto => !codigosAnteriores.has(produto.codigo));
    lista.replaceChildren(...estado.produtos.map((produto, indice) => {
        const classe = !codigosAnteriores.has(produto.codigo) ? "no no-novo" :
            produto.codigo === alterado ? "no atualizado" : "no";
        const no = elemento("li", classe);
        no.dataset.codigo = produto.codigo;
        const cartao = elemento("div", "no-cartao");
        const dado = elemento("div", "no-dado");
        if (indice === 0) dado.append(elemento("small", "no-cabeca", "HEAD · INÍCIO"));
        dado.append(elemento("small", "", "DADO"));
        const botao = elemento("button", "", produto.nome);
        botao.type = "button";
        botao.disabled = etapaGuia >= 0;
        botao.addEventListener("click", () => abrirEditor(produto));
        dado.append(botao);
        const proximo = elemento("div", "no-proximo");
        proximo.append(elemento("small", "", "PRÓXIMO"));
        proximo.append(elemento("strong", "", estado.produtos[indice + 1]?.nome ?? "null"));
        cartao.append(dado, proximo);
        no.append(cartao);
        if (produtoNovo && produto.codigo === caudaAnterior) no.classList.add("no-ponteiro-atualizado");
        return no;
    }));
    porId("lista-vazia").hidden = estado.produtos.length > 0;
    porId("fim-lista").hidden = estado.produtos.length === 0;
    desenharPilha(pilhaMudou);
    porId("desfazer").disabled = etapaGuia >= 0 || estado.movimentos.length === 0;
    porId("exemplo").disabled = etapaGuia >= 0 || estado.produtos.length > 0;
    porId("exemplo").title = estado.produtos.length > 0 ? "Disponível com a lista vazia" : "Abre com duas compras já registradas";
    porId("novo").disabled = etapaGuia >= 0;
    porId("abrir-guia").disabled = etapaGuia >= 0 || estado.produtos.length > 0;
    porId("abrir-guia").title = estado.produtos.length > 0 ? "Reinicie a sessão para começar do estoque vazio" : "";
}

function topoDoEstado(fotografia) {
    const topo = fotografia.movimentos[0];
    return topo ? topo.tipo + " · " + topo.produto : "Pilha vazia";
}

function desenharGuia(anterior) {
    const etapa = roteiroGuia[etapaGuia];
    porId("guia-progresso").textContent = "Etapa " + (etapaGuia + 1) + " de " + roteiroGuia.length;
    porId("guia-barra").max = roteiroGuia.length;
    porId("guia-barra").value = etapaGuia + 1;
    porId("titulo-guia").textContent = etapa.titulo;
    porId("guia-explicacao").textContent = etapa.texto;
    porId("lista-aula").hidden = !etapa.lista;
    if (etapa.lista) {
        porId("lista-aula-titulo").textContent = etapa.lista[0];
        porId("lista-aula-texto").textContent = etapa.lista[1];
    }
    porId("avancar-guia").textContent = estado.demo && !etapa.rota ? "Reiniciar o exemplo" : etapa.botao;

    const indiceProduto = etapa.foco ?? 0;
    const produto = estado.produtos[indiceProduto];
    const produtoAnterior = anterior.produtos[indiceProduto];
    const saldoAnterior = produtoAnterior?.estoque ?? 0;
    const linhas = [
        ["Plano de compras", produtoAnterior ? produtoAnterior.pendente + " un. pendentes" : "Sem item no plano",
            produto ? produto.pendente + " un. pendentes" : "Sem item no plano"],
        [produto ? "Estoque · " + produto.nome : "Estoque", saldoAnterior + " un.", (produto?.estoque ?? 0) + " un."],
        ["Reposição do item", produtoAnterior?.repor ? produtoAnterior.repor + " un. a repor" : "Sem aviso",
            produto?.repor ? produto.repor + " un. a repor" : "Sem aviso"],
        ["Gasto acumulado", moeda.format(anterior.gasto), moeda.format(estado.gasto)],
        ["Topo da pilha", topoDoEstado(anterior), topoDoEstado(estado)],
    ];
    porId("guia-valores").replaceChildren(...linhas.map(([rotulo, antes, depois]) => {
        const mudou = antes !== depois;
        const bloco = elemento("div", mudou ? "guia-valor mudou atualizado" : "guia-valor");
        bloco.append(elemento("span", "guia-rotulo", rotulo));
        if (mudou) bloco.append(elemento("span", "guia-antes", "Antes: " + antes));
        bloco.append(elemento("strong", "", depois));
        return bloco;
    }));
}

function fecharGuia() {
    if (enviando) return;
    etapaGuia = -1;
    porId("guia").hidden = true;
    painelDeTrabalho.append(estruturas);
    atualizar({ ...estado, alterado: null }, false);
    (porId("abrir-guia").disabled ? porId("novo") : porId("abrir-guia")).focus();
}

function agendarGuia() {
    clearTimeout(timerGuia);
    if (estado.demo && !pausado) {
        timerGuia = setTimeout(() => avancarGuia(true), INTERVALO_GUIA);
    }
}

function definirPausa(valor) {
    pausado = valor;
    porId("pausar-guia").textContent = pausado ? "Retomar" : "Pausar";
    porId("guia-reproducao").textContent = pausado ? "Demonstração pausada" : "Reprodução automática";
    agendarGuia();
}

async function avancarGuia(automatico = false) {
    if (enviando || etapaGuia < 0) return;
    clearTimeout(timerGuia);
    const etapa = roteiroGuia[etapaGuia];
    if (!etapa.rota && !estado.demo) {
        fecharGuia();
        return;
    }
    enviando = true;
    porId("avancar-guia").disabled = true;
    porId("fechar-guia").disabled = true;
    porId("guia-erro").hidden = true;
    try {
        const anterior = estado;
        const dados = { ...etapa.dados };
        if (etapa.produto !== undefined) dados.codigo = estado.produtos[etapa.produto].codigo;
        const novoEstado = await requisitar(etapa.rota ?? "reiniciar-demo", dados);
        etapaGuia = etapa.rota ? etapaGuia + 1 : 0;
        atualizar(novoEstado, ["comprar", "comprar-tudo", "entrada", "saida", "desfazer"].includes(etapa.rota));
        desenharGuia(etapa.rota ? anterior : novoEstado);
        if (!automatico) porId("avancar-guia").focus({ preventScroll: true });
    } catch (erro) {
        if (estado.demo) definirPausa(true);
        porId("guia-erro").textContent = erro.message;
        porId("guia-erro").hidden = false;
    } finally {
        enviando = false;
        porId("avancar-guia").disabled = false;
        porId("fechar-guia").disabled = false;
        agendarGuia();
    }
}

function atualizar(novoEstado, pilhaMudou) {
    estado = novoEstado;
    for (const total of ["estimado", "gasto", "pendente"]) {
        porId(total).textContent = moeda.format(estado[total]);
    }
    porId("reposicao").textContent = estado.produtos.filter(produto => produto.repor > 0).length;
    desenharProdutos(estado.alterado);
    desenharEstruturas(estado.alterado, pilhaMudou);
}

function prepararCampos(novaAcao) {
    acao = novaAcao;
    const config = operacoes[acao];
    porId("titulo-editor").textContent = config.titulo;
    porId("confirmar").textContent = acao === "cadastrar" ? "Cadastrar" : "Confirmar";
    porId("campo-nome").hidden = acao !== "cadastrar";
    porId("nome").disabled = acao !== "cadastrar";
    porId("campo-quantidade").hidden = !config.quantidade;
    campoQuantidade.disabled = !config.quantidade;
    porId("rotulo-quantidade").textContent = config.quantidade ?? "";
    campoQuantidade.min = acao === "minimo" ? "0" : "1";
    campoQuantidade.removeAttribute("max");
    campoQuantidade.value = "";
    porId("campo-preco").hidden = !config.preco;
    campoPreco.disabled = !config.preco;
    porId("rotulo-preco").textContent = config.preco ?? "";
    campoPreco.value = "";

    if (produtoAtual) {
        if (acao === "planejar") {
            campoQuantidade.value = produtoAtual.planejada;
            campoQuantidade.min = String(Math.max(1, produtoAtual.comprada));
            campoPreco.value = produtoAtual.preco.replace(".", ",");
        } else if (acao === "minimo") {
            campoQuantidade.value = produtoAtual.minimo;
        } else if (acao === "comprar") {
            campoQuantidade.max = produtoAtual.pendente;
        } else if (acao === "saida") {
            campoQuantidade.max = produtoAtual.estoque;
        }
        if (acao.startsWith("comprar")) campoPreco.value = produtoAtual.preco.replace(".", ",");
    }
    erroNoFormulario("");
}

function abrirEditor(produto = null) {
    if (enviando || editor.open || etapaGuia >= 0) return;
    produtoAtual = produto;
    formulario.reset();
    porId("campo-operacao").hidden = !produto;
    porId("editor-detalhes").hidden = !produto;
    if (produto) {
        porId("editor-detalhes").textContent = "#" + produto.codigo + " " + produto.nome
            + " · " + produto.pendente + " pendentes · " + produto.estoque + " em estoque";
        const seletor = porId("operacao");
        seletor.querySelector('[value="comprar"]').disabled = produto.pendente === 0;
        seletor.querySelector('[value="comprar-tudo"]').disabled = produto.pendente === 0;
        seletor.querySelector('[value="saida"]').disabled = produto.estoque === 0;
        seletor.value = produto.pendente > 0 ? "comprar" : "entrada";
        prepararCampos(seletor.value);
    } else {
        prepararCampos("cadastrar");
    }
    editor.showModal();
    (produto ? porId("operacao") : porId("nome")).focus();
}

async function enviar(caminho, dados, sucesso, noEditor = false) {
    if (enviando) return;
    enviando = true;
    porId("confirmar").disabled = true;
    try {
        const novoEstado = await requisitar(caminho, dados);
        if (noEditor) editor.close();
        atualizar(novoEstado, ["comprar", "comprar-tudo", "entrada", "saida", "desfazer", "exemplo"].includes(caminho));
        mensagem(sucesso);
        if (noEditor) {
            const botao = document.querySelector('[data-produto="' + novoEstado.alterado + '"]');
            (botao ?? porId("novo")).focus();
        }
    } catch (erro) {
        if (noEditor && editor.open) erroNoFormulario(erro.message);
        else mensagem(erro.message, true);
    } finally {
        enviando = false;
        porId("confirmar").disabled = false;
    }
}

porId("novo").addEventListener("click", () => abrirEditor());

function aplicarTema(claro) {
    document.documentElement.dataset.tema = claro ? "claro" : "escuro";
    porId("tema").textContent = claro ? "Tema escuro" : "Tema claro";
    document.querySelector('meta[name="theme-color"]').content = claro ? "#f3f6f2" : "#101513";
}

aplicarTema(new URLSearchParams(location.search).get("tema") === "claro");
porId("tema").addEventListener("click", () => {
    const claro = document.documentElement.dataset.tema !== "claro";
    aplicarTema(claro);
    const url = new URL(location.href);
    if (claro) url.searchParams.set("tema", "claro");
    else url.searchParams.delete("tema");
    history.replaceState(null, "", url);
});
function abrirGuia() {
    if (!estado || enviando || estado.produtos.length) return;
    etapaGuia = 0;
    mensagem("");
    porId("guia-erro").hidden = true;
    porId("guia").hidden = false;
    porId("guia-estruturas").append(estruturas);
    desenharEstruturas(null, false);
    desenharGuia(estado);
    porId("titulo-guia").focus();
}
porId("abrir-guia").addEventListener("click", abrirGuia);
porId("avancar-guia").addEventListener("click", () => avancarGuia());
porId("pausar-guia").addEventListener("click", () => definirPausa(!pausado));
porId("fechar-guia").addEventListener("click", fecharGuia);
porId("operacao").addEventListener("change", evento => prepararCampos(evento.target.value));
porId("fechar").addEventListener("click", () => editor.close());
porId("cancelar").addEventListener("click", () => editor.close());
porId("busca").addEventListener("input", () => desenharProdutos());
porId("exemplo").addEventListener("click", () => enviar("exemplo", {}, "Exemplo da farmácia carregado."));
porId("desfazer").addEventListener("click", () => enviar("desfazer", {}, "Última movimentação desfeita. Confira o novo topo da pilha."));
formulario.addEventListener("submit", evento => {
    evento.preventDefault();
    const dados = new FormData(formulario);
    if (produtoAtual) dados.set("codigo", produtoAtual.codigo);
    enviar(acao, dados, operacoes[acao].mensagem, true);
});
for (const botao of document.querySelectorAll("button[data-filtro]")) {
    botao.addEventListener("click", () => {
        filtro = botao.dataset.filtro;
        for (const opcao of document.querySelectorAll("button[data-filtro]")) {
            opcao.setAttribute("aria-pressed", String(filtro === opcao.dataset.filtro));
        }
        desenharProdutos();
    });
}

requisitar("estado").then(async novoEstado => {
    if (novoEstado.demo) {
        novoEstado = await requisitar("reiniciar-demo", {});
        document.body.dataset.demo = "true";
        porId("fechar-guia").hidden = true;
        porId("pausar-guia").hidden = false;
        porId("guia-reproducao").hidden = false;
    }
    atualizar(novoEstado, false);
    if (novoEstado.demo) {
        abrirGuia();
        definirPausa(matchMedia("(prefers-reduced-motion: reduce)").matches);
    }
})
    .catch(erro => mensagem(erro.message, true));
