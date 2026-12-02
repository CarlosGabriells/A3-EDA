"use strict";

const porId = id => document.getElementById(id);
const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const editor = porId("editor");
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

const roteiroGuia = [
    { titulo: "A farmácia começa vazia", texto: "Primeiro vamos dizer o que a farmácia quer comprar. Cada cadastro cria um nó na lista.", botao: "Cadastrar os produtos", rota: "preparar-exemplo" },
    { titulo: "Os produtos entraram no plano", texto: "O plano pede 5 curativos a R$ 10,50 cada. Como nenhuma compra ocorreu, o estoque e o gasto continuam zerados.", botao: "Comprar 2 curativos", rota: "comprar", produto: 0, dados: { quantidade: 2, preco: "11.20" } },
    { titulo: "A compra foi parcial", texto: "Entraram 2 curativos a R$ 11,20 cada. Ainda faltam 3, e a compra de curativo virou o topo da pilha.", botao: "Comprar todo o soro", rota: "comprar-tudo", produto: 1, dados: { preco: "4.90" } },
    { titulo: "O soro virou o novo topo", texto: "As 3 unidades de soro custaram R$ 14,70. O gasto total chegou a R$ 37,10 e as duas compras ficaram na pilha.", botao: "Retirar 1 curativo", rota: "saida", produto: 0, dados: { quantidade: 1 } },
    { titulo: "A saída alterou o estoque", texto: "O saldo do curativo caiu para 1. A farmácia quer manter pelo menos 3, então o painel sugere repor 2. O gasto continua igual.", botao: "Desfazer a saída", rota: "desfazer" },
    { titulo: "A pilha voltou ao topo anterior", texto: "O curativo voltou a ter 2 unidades. A compra de soro reapareceu no topo e pode ser desfeita agora.", botao: "Desfazer a compra de soro", rota: "desfazer" },
    { titulo: "O soro voltou a ficar pendente", texto: "A pilha removeu a compra de soro e restaurou o saldo e o gasto anteriores. A compra de curativo continua registrada.", botao: "Concluir demonstração" },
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

function desenharEstruturas(alterado, pilhaMudou) {
    const lista = porId("nos");
    const pilha = porId("pilha");
    lista.replaceChildren(...estado.produtos.map((produto, indice) => {
        const no = elemento("li", produto.codigo === alterado ? "no atualizado" : "no");
        const botao = elemento("button", "", produto.nome);
        botao.type = "button";
        botao.disabled = etapaGuia >= 0;
        if (indice === 0) botao.append(elemento("small", "", "INÍCIO"));
        botao.addEventListener("click", () => abrirEditor(produto));
        no.append(botao);
        return no;
    }));
    porId("lista-vazia").hidden = estado.produtos.length > 0;

    pilha.replaceChildren(...estado.movimentos.map((movimento, indice) => {
        const no = elemento("li", pilhaMudou && indice === 0 ? "atualizado" : "");
        const titulo = movimento.tipo + " de " + movimento.produto;
        const rotulo = indice === 0 ? "Topo · " + titulo : titulo;
        no.append(elemento("span", "", rotulo), elemento("span", "", movimento.quantidade + " un."));
        return no;
    }));
    porId("pilha-vazia").hidden = estado.movimentos.length > 0;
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
    porId("guia-progresso").textContent = "Etapa " + etapaGuia + " de " + (roteiroGuia.length - 1);
    porId("titulo-guia").textContent = etapa.titulo;
    porId("guia-explicacao").textContent = etapa.texto;
    porId("avancar-guia").textContent = etapa.botao;

    const indiceProduto = etapaGuia === 3 || etapaGuia === 6 ? 1 : 0;
    const produto = estado.produtos[indiceProduto];
    const saldoAnterior = anterior.produtos[indiceProduto]?.estoque ?? 0;
    const linhas = [
        ["Plano de compras", anterior.produtos.length + " produtos", estado.produtos.length + " produtos"],
        [produto ? "Estoque · " + produto.nome : "Estoque", saldoAnterior + " un.", (produto?.estoque ?? 0) + " un."],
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
    atualizar({ ...estado, alterado: null }, false);
    (porId("abrir-guia").disabled ? porId("novo") : porId("abrir-guia")).focus();
}

async function avancarGuia() {
    if (enviando || etapaGuia < 0) return;
    const etapa = roteiroGuia[etapaGuia];
    if (!etapa.rota) {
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
        const novoEstado = await requisitar(etapa.rota, dados);
        etapaGuia++;
        atualizar(novoEstado, true);
        desenharGuia(anterior);
        porId("titulo-guia").focus({ preventScroll: true });
    } catch (erro) {
        porId("guia-erro").textContent = erro.message;
        porId("guia-erro").hidden = false;
    } finally {
        enviando = false;
        porId("avancar-guia").disabled = false;
        porId("fechar-guia").disabled = false;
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
porId("abrir-guia").addEventListener("click", () => {
    if (!estado || enviando || estado.produtos.length) return;
    etapaGuia = 0;
    mensagem("");
    porId("guia-erro").hidden = true;
    porId("guia").hidden = false;
    desenharEstruturas(null, false);
    desenharGuia(estado);
    porId("titulo-guia").focus();
});
porId("avancar-guia").addEventListener("click", avancarGuia);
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

requisitar("estado").then(novoEstado => atualizar(novoEstado, false))
    .catch(erro => mensagem(erro.message, true));
