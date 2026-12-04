package quinas.semantica;

import java.util.*;
import quinas.node.*;

/** Analisa a AST com listas planas da Etapa 4 refatorada. Uma instancia por programa. */
public final class AnalisadorSemantico {
    public enum FormaNumero { INTEIRO, REAL, DINAMICO }
    private final TabelaSimbolos tabela = new TabelaSimbolos();
    private final List<String> erros = new ArrayList<>();
    private final Map<PExp, Tipo> tipos = new IdentityHashMap<>();
    private final Map<PExp, FormaNumero> formas = new IdentityHashMap<>();
    private final Map<Simbolo, FormaNumero> formasConstantes = new IdentityHashMap<>();
    private final Map<Node, Simbolo> vinculos = new IdentityHashMap<>();
    private final Set<PExp> promover = Collections.newSetFromMap(new IdentityHashMap<PExp, Boolean>());
    private final Set<PExp> promoverEmExecucao = Collections.newSetFromMap(new IdentityHashMap<PExp, Boolean>());
    private ADefinicaoFuncao entrada;
    private int blocos;
    private boolean analisado;

    public TabelaSimbolos getTabela() { return tabela; }
    public List<String> getErros() { return Collections.unmodifiableList(erros); }
    public Tipo getTipo(PExp exp) { return tipos.get(exp); }
    public FormaNumero getForma(PExp exp) { return formas.get(exp); }
    public Simbolo getSimbolo(Node no) { return vinculos.get(no); }
    public boolean promoverParaReal(PExp exp) { return promover.contains(exp); }
    public boolean requerPromocaoDinamica(PExp operacao) { return promoverEmExecucao.contains(operacao); }
    public ADefinicaoFuncao getEntrada() { return entrada; }

    public boolean analisar(Start raiz) {
        if (analisado) throw new IllegalStateException("Use uma instancia por programa");
        analisado = true;
        ARaizPrograma programa = (ARaizPrograma) raiz.getPPrograma();
        registrarNativas();
        Map<ADefinicaoFuncao, Tipo> assinaturas = new IdentityHashMap<>();
        int entradas = 0;
        // Primeira passagem: todas as assinaturas globais.
        for (PFuncao p : programa.getFuncao()) {
            ADefinicaoFuncao f = (ADefinicaoFuncao) p;
            Tipo assinatura = assinatura(f);
            assinaturas.put(f, assinatura);
            Simbolo s = declarar(tabela.global, f.getIdFuncao(), Simbolo.Categoria.FUNCAO, assinatura, true);
            if (s != null) vinculos.put(f, s);
            if (f.getDeclarFunct() != null) {
                entradas++;
                if (entradas == 1) entrada = f;
            }
        }
        if (entradas != 1) {
            erro(tabela.global, null, "Esperada exatamente uma funcao com ++; encontradas " + entradas);
            entrada = null;
        }
        // Segunda passagem: parametros, corpos e escopos locais.
        for (PFuncao p : programa.getFuncao()) {
            ADefinicaoFuncao f = (ADefinicaoFuncao) p;
            Escopo e = tabela.novoEscopo(f.getIdFuncao().getText(), tabela.global);
            for (PParametro param : f.getParametro()) {
                Token nome;
                Simbolo.Categoria categoria;
                if (param instanceof APrimitivoParametro) {
                    nome = ((APrimitivoParametro) param).getId();
                    categoria = Simbolo.Categoria.PARAMETRO;
                } else {
                    nome = ((ADefinicaoAssinatura) ((AFuncaoParametro) param).getAssinatura()).getIdFuncao();
                    categoria = Simbolo.Categoria.PARAMETRO_FUNCIONAL;
                }
                Simbolo s = declarar(e, nome, categoria, tipoParametro(param), true);
                if (s != null) vinculos.put(param, s);
            }
            conferir(assinaturas.get(f).retorno, tipo(f.getExp(), e), e, f.getIdFuncao(), "Retorno da funcao");
        }
        return erros.isEmpty();
    }

    private void registrarNativas() {
        Tipo t = Tipo.funcao(Tipo.NUMERO, Collections.singletonList(Tipo.NUMERO));
        for (String nome : Arrays.asList("Seno", "Cosseno", "Tangente", "Logaritmo"))
            tabela.global.declarar(new Simbolo(nome, Simbolo.Categoria.NATIVA, t, true));
    }

    private Tipo primitivo(PTipo t) { return t instanceof ANumeroTipo ? Tipo.NUMERO : Tipo.BOOLEANO; }

    private Tipo assinatura(ADefinicaoFuncao f) {
        List<Tipo> params = new ArrayList<>();
        for (PParametro p : f.getParametro()) params.add(tipoParametro(p));
        return Tipo.funcao(primitivo(f.getTipo()), params);
    }

    private Tipo tipoParametro(PParametro p) {
        if (p instanceof APrimitivoParametro) return primitivo(((APrimitivoParametro) p).getTipo());
        return assinatura((ADefinicaoAssinatura) ((AFuncaoParametro) p).getAssinatura());
    }

    private Tipo assinatura(ADefinicaoAssinatura a) {
        List<Tipo> params = new ArrayList<>();
        for (PParametroAssinatura p : a.getParametroAssinatura()) {
            if (p instanceof APrimitivoParametroAssinatura)
                params.add(primitivo(((APrimitivoParametroAssinatura) p).getTipo()));
            else params.add(assinatura((ADefinicaoAssinatura) ((AFuncaoParametroAssinatura) p).getAssinatura()));
        }
        return Tipo.funcao(primitivo(a.getTipo()), params);
    }

    private void erro(Escopo e, Token token, String msg) {
        String pos = token == null ? "" : " linha " + token.getLine() + ":" + token.getPos();
        erros.add("[" + e.nome + pos + "] " + msg);
    }

    private Simbolo declarar(Escopo e, Token nome, Simbolo.Categoria categoria, Tipo tipo, boolean definido) {
        Simbolo s = new Simbolo(nome.getText(), categoria, tipo, definido);
        if (e.declarar(s)) return s;
        erro(e, nome, "Identificador ja declarado neste escopo: " + nome.getText());
        return null;
    }

    private Simbolo resolver(Escopo e, Token nome, Node no) {
        Simbolo s = e.buscar(nome.getText());
        if (s == null) { erro(e, nome, "Identificador nao declarado: " + nome.getText()); return null; }
        vinculos.put(no, s);
        if (!s.estaDefinido()) { erro(e, nome, "Identificador usado antes da inicializacao: " + nome.getText()); return null; }
        return s;
    }

    private boolean conferir(Tipo esperado, Tipo obtido, Escopo e, Token token, String contexto) {
        if (esperado.aceita(obtido)) return obtido != Tipo.ERRO && esperado != Tipo.ERRO;
        erro(e, token, contexto + ": esperado " + esperado + ", encontrado " + obtido);
        return false;
    }

    private Tipo anotar(PExp exp, Tipo t, FormaNumero forma) {
        tipos.put(exp, t);
        if (t == Tipo.NUMERO) formas.put(exp, forma == null ? FormaNumero.DINAMICO : forma);
        return t;
    }

    private Tipo anotar(PExp exp, Tipo t) { return anotar(exp, t, null); }

    private Tipo tipo(PExp no, Escopo e) {
        if (no instanceof AInteiroExp) return anotar(no, Tipo.NUMERO, FormaNumero.INTEIRO);
        if (no instanceof ARealExp) return anotar(no, Tipo.NUMERO, FormaNumero.REAL);
        if (no instanceof ABooleanoExp) return anotar(no, Tipo.BOOLEANO);
        if (no instanceof AIdentificadorExp) return referencia(no, ((AIdentificadorExp) no).getId(), e);
        if (no instanceof AConstanteExp) return referencia(no, ((AConstanteExp) no).getIdConst(), e);
        if (no instanceof AChamadaExp) return chamada((AChamadaExp) no, e);
        if (no instanceof ABlocoExp) return bloco((ABlocoExp) no, e);
        if (no instanceof AGuardaExp) return guarda((AGuardaExp) no, e);
        if (no instanceof AMenosUnarioExp) {
            PExp filho = ((AMenosUnarioExp) no).getExp();
            return conferir(Tipo.NUMERO, tipo(filho, e), e, null, "Menos unario")
                ? anotar(no, Tipo.NUMERO, formas.get(filho)) : anotar(no, Tipo.ERRO);
        }
        if (no instanceof ANegacaoExp) {
            return conferir(Tipo.BOOLEANO, tipo(((ANegacaoExp) no).getExp(), e), e, null, "Negacao")
                ? anotar(no, Tipo.BOOLEANO) : anotar(no, Tipo.ERRO);
        }
        if (no instanceof ASomaExp) {
            ASomaExp n = (ASomaExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "+", Operacao.NUM);
        }
        if (no instanceof ASubtracaoExp) {
            ASubtracaoExp n = (ASubtracaoExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "-", Operacao.NUM);
        }
        if (no instanceof AMultiplicacaoExp) {
            AMultiplicacaoExp n = (AMultiplicacaoExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, ".", Operacao.NUM);
        }
        if (no instanceof ADivisaoExp) {
            ADivisaoExp n = (ADivisaoExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "/", Operacao.REAL);
        }
        if (no instanceof ADivisaoInteiraExp) {
            ADivisaoInteiraExp n = (ADivisaoInteiraExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "//", Operacao.INT);
        }
        if (no instanceof ARestoExp) {
            ARestoExp n = (ARestoExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "resto", Operacao.NUM);
        }
        if (no instanceof AMaiorExp) {
            AMaiorExp n = (AMaiorExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, ">>", Operacao.REL);
        }
        if (no instanceof AMenorExp) {
            AMenorExp n = (AMenorExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "<<", Operacao.REL);
        }
        if (no instanceof AIgualExp) {
            AIgualExp n = (AIgualExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "==", Operacao.IGUAL);
        }
        if (no instanceof AEExp) {
            AEExp n = (AEExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "^", Operacao.BOOL);
        }
        if (no instanceof AOuExp) {
            AOuExp n = (AOuExp) no;
            return binario(no, n.getEsq(), n.getDir(), e, "v", Operacao.BOOL);
        }
        if (no instanceof APotenciaExp) {
            APotenciaExp n = (APotenciaExp) no;
            return binario(no, n.getBase(), n.getExpoente(), e, "potencia", Operacao.POT);
        }
        throw new IllegalStateException("Expressao nao tratada: " + no.getClass().getName());
    }

    private enum Operacao { NUM, REAL, INT, REL, IGUAL, BOOL, POT }

    private Tipo binario(PExp no, PExp esq, PExp dir, Escopo e, String op, Operacao modo) {
        Tipo a = tipo(esq, e), b = tipo(dir, e);
        if (a == Tipo.ERRO || b == Tipo.ERRO) return anotar(no, Tipo.ERRO);
        if (modo == Operacao.IGUAL) {
            if (!a.equals(b) || a.categoria == Tipo.Categoria.FUNCAO) {
                erro(e, null, "Operador " + op + " exige operandos de tipos compativeis: " + a + ", " + b);
                return anotar(no, Tipo.ERRO);
            }
            if (a == Tipo.NUMERO) promover(no, esq, dir, false);
            return anotar(no, Tipo.BOOLEANO);
        }
        Tipo exigido = modo == Operacao.BOOL ? Tipo.BOOLEANO : Tipo.NUMERO;
        if (a != exigido || b != exigido) {
            erro(e, null, "Operador " + op + " exige dois operandos " + exigido + "; encontrados " + a + ", " + b);
            return anotar(no, Tipo.ERRO);
        }
        if (modo == Operacao.BOOL) return anotar(no, Tipo.BOOLEANO);
        FormaNumero forma = promover(no, esq, dir, modo == Operacao.REAL);
        if (modo == Operacao.REL) return anotar(no, Tipo.BOOLEANO);
        if (modo == Operacao.INT) forma = FormaNumero.INTEIRO;
        if (modo == Operacao.POT && forma != FormaNumero.REAL) forma = FormaNumero.DINAMICO;
        return anotar(no, Tipo.NUMERO, forma);
    }

    // Anotacoes de promocao; o backend executara as conversoes.
    private FormaNumero promover(PExp operacao, PExp esq, PExp dir, boolean forcarReal) {
        FormaNumero a = formas.get(esq), b = formas.get(dir);
        if (forcarReal || a == FormaNumero.REAL || b == FormaNumero.REAL) {
            if (a == FormaNumero.INTEIRO) promover.add(esq);
            if (b == FormaNumero.INTEIRO) promover.add(dir);
            if (a == FormaNumero.DINAMICO || b == FormaNumero.DINAMICO) promoverEmExecucao.add(operacao);
            return FormaNumero.REAL;
        }
        if (a == FormaNumero.DINAMICO || b == FormaNumero.DINAMICO) {
            promoverEmExecucao.add(operacao);
            return FormaNumero.DINAMICO;
        }
        return FormaNumero.INTEIRO;
    }

    private Tipo referencia(PExp no, Token token, Escopo e) {
        Simbolo s = resolver(e, token, no);
        if (s == null) return anotar(no, Tipo.ERRO);
        if (s.tipo.categoria == Tipo.Categoria.FUNCAO) {
            erro(e, token, "Esperado valor primitivo, encontrada funcao " + s.nome);
            return anotar(no, Tipo.ERRO);
        }
        return anotar(no, s.tipo, formasConstantes.get(s));
    }

    private Tipo chamada(AChamadaExp no, Escopo e) {
        Simbolo s = resolver(e, no.getIdFuncao(), no);
        List<Tipo> obtidos = new ArrayList<>();
        for (PArgumento arg : no.getArgumento()) {
            if (arg instanceof AExpressaoArgumento) obtidos.add(tipo(((AExpressaoArgumento) arg).getExp(), e));
            else {
                Token nome = ((AFuncaoArgumento) arg).getIdFuncao();
                Simbolo f = resolver(e, nome, arg);
                if (f != null && f.tipo.categoria != Tipo.Categoria.FUNCAO) {
                    erro(e, nome, "Argumento funcional deve ser uma funcao"); f = null;
                }
                obtidos.add(f == null ? Tipo.ERRO : f.tipo);
            }
        }
        if (s == null) return anotar(no, Tipo.ERRO);
        if (s.tipo.categoria != Tipo.Categoria.FUNCAO) {
            erro(e, no.getIdFuncao(), "Identificador nao e uma funcao: " + s.nome);
            return anotar(no, Tipo.ERRO);
        }
        boolean ok = true;
        if (s.tipo.parametros.size() != obtidos.size()) {
            erro(e, no.getIdFuncao(), "Chamada de " + s.nome + ": esperados " + s.tipo.parametros.size() + " argumentos, encontrados " + obtidos.size());
            ok = false;
        }
        for (int i = 0; i < Math.min(s.tipo.parametros.size(), obtidos.size()); i++)
            ok = conferir(s.tipo.parametros.get(i), obtidos.get(i), e, no.getIdFuncao(), "Argumento " + (i + 1) + " de " + s.nome) && ok;
        return anotar(no, ok ? s.tipo.retorno : Tipo.ERRO,
            s.categoria == Simbolo.Categoria.NATIVA ? FormaNumero.REAL : FormaNumero.DINAMICO);
    }

    private Tipo bloco(ABlocoExp no, Escopo pai) {
        Escopo e = tabela.novoEscopo(pai.nome + "/bloco" + (++blocos), pai);
        for (PDeclaracaoConstante p : no.getDeclaracaoConstante()) {
            ADefinicaoDeclaracaoConstante d = (ADefinicaoDeclaracaoConstante) p;
            Tipo declarado = primitivo(d.getTipo());
            Simbolo s = declarar(e, d.getIdConst(), Simbolo.Categoria.CONSTANTE, declarado, false);
            if (s != null) vinculos.put(d, s);
            Tipo inicial = tipo(d.getExp(), e);
            boolean ok = conferir(declarado, inicial, e, d.getIdConst(), "Inicializacao de " + d.getIdConst().getText());
            // Uma declaracao com erro nao se torna uma definicao valida.
            if (s != null && ok) {
                s.definir();
                if (declarado == Tipo.NUMERO) formasConstantes.put(s, formas.get(d.getExp()));
            }
        }
        Tipo t = tipo(no.getExp(), e);
        return anotar(no, t, formas.get(no.getExp()));
    }

    private Tipo guarda(AGuardaExp no, Escopo e) {
        Tipo padrao = tipo(no.getExp(), e);
        FormaNumero forma = formas.get(no.getExp());
        boolean ok = padrao != Tipo.ERRO;
        for (PClausula p : no.getClausula()) {
            ACasoClausula c = (ACasoClausula) p;
            ok = conferir(Tipo.BOOLEANO, tipo(c.getCondicao(), e), e, null, "Condicao de guarda") && ok;
            Tipo resultado = tipo(c.getResultado(), e);
            ok = conferir(padrao, resultado, e, null, "Resultado de guarda") && ok;
            if (forma != formas.get(c.getResultado())) forma = FormaNumero.DINAMICO;
        }
        return anotar(no, ok ? padrao : Tipo.ERRO, forma);
    }
}
