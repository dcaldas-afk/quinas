package quinas.geracaoCodigo;

import java.math.BigInteger;
import java.util.*;
import quinas.node.*;
import quinas.semantica.*;

public final class GeradorC {
    private final AnalisadorSemantico sem;
    private final Map<Simbolo, String> nomes = new IdentityHashMap<>();
    private final Map<Tipo, String> tiposFuncionais = new LinkedHashMap<>();
    private final StringBuilder typedefs = new StringBuilder();
    private final StringBuilder corpo = new StringBuilder();
    private int indentacao, simbolos, temporarios;
    private boolean usado;

    public GeradorC(AnalisadorSemantico sem) { this.sem = Objects.requireNonNull(sem); }

    public String gerar(Start raiz) {
        if (usado) throw new IllegalStateException("Use um gerador por programa");
        usado = true;
        if (!sem.getErros().isEmpty() || sem.getEntrada() == null)
            throw new IllegalArgumentException("Execute a analise semantica com sucesso antes de gerar C");
        ARaizPrograma programa = (ARaizPrograma) raiz.getPPrograma();
        // Emitir todos os prototipos antes dos corpos, inclusive para recursao mutua.
        for (PFuncao p : programa.getFuncao()) linha(cabecalho((ADefinicaoFuncao)p) + ";");
        linha("");
        for (PFuncao p : programa.getFuncao()) funcao((ADefinicaoFuncao)p);
        main();
        return "/* Gerado pelo compilador Quinas - Etapa 6. */\n" + RuntimeC.CODIGO + "\n"
            + typedefs + "\n" + corpo;
    }

    private void linha(String texto) {
        for (int i = 0; i < indentacao; i++) corpo.append("    ");
        corpo.append(texto).append('\n');
    }
    private void abrir(String texto) { linha(texto + " {"); indentacao++; }
    private void fechar() { indentacao--; linha("}"); }

    private String tipoC(Tipo t) {
        if (t == Tipo.NUMERO) return "QNumero";
        if (t == Tipo.BOOLEANO) return "bool";
        if (t == null || t.categoria != Tipo.Categoria.FUNCAO)
            throw new IllegalStateException("Tipo ausente ou invalido: " + t);
        String existente = tiposFuncionais.get(t);
        if (existente != null) return existente;
        List<String> ps = new ArrayList<>();
        for (Tipo p : t.parametros) ps.add(tipoC(p));
        String r = tipoC(t.retorno);
        String nome = "QFuncao" + (tiposFuncionais.size() + 1);
        tiposFuncionais.put(t, nome);
        typedefs.append("typedef ").append(r).append(" (*").append(nome).append(")(")
            .append(ps.isEmpty() ? "void" : String.join(", ", ps)).append(");\n");
        return nome;
    }
    private Simbolo simbolo(Node n) {
        Simbolo s = sem.getSimbolo(n);
        if (s == null) throw new IllegalStateException("No sem vinculo semantico: " + n.getClass().getSimpleName());
        return s;
    }
    private String nome(Simbolo s) {
        if (s.categoria == Simbolo.Categoria.NATIVA) {
            switch (s.nome) {
                case "Seno": return "q_seno";
                case "Cosseno": return "q_cosseno";
                case "Tangente": return "q_tangente";
                case "Logaritmo": return "q_logaritmo";
                default: throw new IllegalStateException("Nativa desconhecida: " + s.nome);
            }
        }
        // Identidade do simbolo, nao apenas seu texto: evita colisoes e sombreamento.
        String n = nomes.get(s);
        if (n == null) { n = "q_s" + (++simbolos) + "_" + s.nome; nomes.put(s, n); }
        return n;
    }
    private String nome(Node n) { return nome(simbolo(n)); }
    private String cabecalho(ADefinicaoFuncao f) {
        Simbolo s = simbolo(f);
        List<String> ps = new ArrayList<>();
        for (PParametro p : f.getParametro()) ps.add(tipoC(simbolo(p).tipo) + " " + nome(p));
        return "static " + tipoC(s.tipo.retorno) + " " + nome(s) + "(" + (ps.isEmpty() ? "void" : String.join(", ", ps)) + ")";
    }
    private void funcao(ADefinicaoFuncao f) {
        abrir(cabecalho(f));
        linha("return " + expressao(f.getExp()) + ";");
        fechar(); linha("");
    }
    private String novoTemp() { return "q_t" + (++temporarios); }
    private String temp(Tipo t, String expr) {
        String n = novoTemp();
        linha(tipoC(t) + " " + n + (expr == null ? "" : " = " + expr) + ";");
        return n;
    }
    private String temp(PExp no, String expr) { return temp(sem.getTipo(no), expr); }

    private String expressao(PExp no) {
        if (no instanceof AInteiroExp) {
            String txt = ((AInteiroExp)no).getNumeralInt().getText();
            BigInteger n = txt.startsWith("0b") ? new BigInteger(txt.substring(2), 2) : new BigInteger(txt, 10);
            if (n.signum() < 0 || n.bitLength() > 63) throw new IllegalArgumentException("Literal inteiro fora de int64: " + txt);
            return temp(no, "q_i(INT64_C(" + n + "))");
        }
        if (no instanceof ARealExp) {
            String txt = ((ARealExp)no).getNumeralReal().getText();
            double n = Double.parseDouble(txt.replace(',', '.'));
            if (!Double.isFinite(n)) throw new IllegalArgumentException("Literal real fora do intervalo: " + txt);
            return temp(no, "q_r(" + Double.toString(n) + ")");
        }
        if (no instanceof ABooleanoExp) return temp(no, ((ABooleanoExp)no).getLiteralBooleano().getText().equals("V") ? "true" : "false");
        if (no instanceof AIdentificadorExp || no instanceof AConstanteExp) return nome(no);
        if (no instanceof AChamadaExp) {
            AChamadaExp n = (AChamadaExp)no;
            List<String> args = new ArrayList<>();
            for (PArgumento a : n.getArgumento()) {
                if (a instanceof AExpressaoArgumento) args.add(expressao(((AExpressaoArgumento)a).getExp()));
                else if (a instanceof AFuncaoArgumento) args.add(nome(a));
                else throw new IllegalStateException("Argumento desconhecido");
            }
            return temp(no, nome(n) + "(" + String.join(", ", args) + ")");
        }
        if (no instanceof ABlocoExp) {
            ABlocoExp n = (ABlocoExp)no;
            String r = temp(no, null);
            linha("{"); indentacao++;
            for (PDeclaracaoConstante p : n.getDeclaracaoConstante()) {
                ADefinicaoDeclaracaoConstante d = (ADefinicaoDeclaracaoConstante)p;
                String valor = expressao(d.getExp());
                linha("const " + tipoC(simbolo(d).tipo) + " " + nome(d) + " = " + valor + ";");
            }
            linha(r + " = " + expressao(n.getExp()) + ";");
            fechar(); return r;
        }
        if (no instanceof AGuardaExp) {
            AGuardaExp n = (AGuardaExp)no;
            String r = temp(no, null);
            guarda(n, new ArrayList<PClausula>(n.getClausula()), 0, r);
            return r;
        }
        if (no instanceof AMenosUnarioExp) return temp(no, "q_menos(" + expressao(((AMenosUnarioExp)no).getExp()) + ")");
        if (no instanceof ANegacaoExp) return temp(no, "!" + expressao(((ANegacaoExp)no).getExp()));
        if (no instanceof AEExp) {
            AEExp n = (AEExp)no; return logico(n, n.getEsq(), n.getDir(), true);
        }
        if (no instanceof AOuExp) {
            AOuExp n = (AOuExp)no; return logico(n, n.getEsq(), n.getDir(), false);
        }
        if (no instanceof ASomaExp) {
            ASomaExp n = (ASomaExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_soma");
        }
        if (no instanceof ASubtracaoExp) {
            ASubtracaoExp n = (ASubtracaoExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_sub");
        }
        if (no instanceof AMultiplicacaoExp) {
            AMultiplicacaoExp n = (AMultiplicacaoExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_mult");
        }
        if (no instanceof ADivisaoExp) {
            ADivisaoExp n = (ADivisaoExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_div");
        }
        if (no instanceof ADivisaoInteiraExp) {
            ADivisaoInteiraExp n = (ADivisaoInteiraExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_divint");
        }
        if (no instanceof ARestoExp) {
            ARestoExp n = (ARestoExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_resto");
        }
        if (no instanceof AMaiorExp) {
            AMaiorExp n = (AMaiorExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_maior");
        }
        if (no instanceof AMenorExp) {
            AMenorExp n = (AMenorExp)no;
            return binario(n, n.getEsq(), n.getDir(), "q_menor");
        }
        if (no instanceof AIgualExp) {
            AIgualExp n = (AIgualExp)no;
            return binario(n, n.getEsq(), n.getDir(), sem.getTipo(n.getEsq()) == Tipo.BOOLEANO ? "==" : "q_igual");
        }
        if (no instanceof APotenciaExp) {
            APotenciaExp n = (APotenciaExp)no;
            return binario(n, n.getBase(), n.getExpoente(), "q_pot");
        }
        throw new IllegalStateException("Expressao nao tratada: " + no.getClass().getSimpleName());
    }
    private String binario(PExp n, PExp esq, PExp dir, String op) {
        String a = expressao(esq), b = expressao(dir);
        // Cada operando ja foi avaliado em uma instrucao separada; ordem esquerda-direita.
        return temp(n, op.equals("==") ? a + " == " + b : op + "(" + a + ", " + b + ")");
    }
    private String logico(PExp n, PExp esq, PExp dir, boolean e) {
        String a = expressao(esq);
        String r = temp(n, a);
        abrir("if (" + (e ? "" : "!") + r + ")");
        linha(r + " = " + expressao(dir) + ";");
        fechar(); return r;
    }
    private void guarda(AGuardaExp n, List<PClausula> cs, int i, String r) {
        if (i == cs.size()) { linha(r + " = " + expressao(n.getExp()) + ";"); return; }
        ACasoClausula c = (ACasoClausula)cs.get(i);
        String cond = expressao(c.getCondicao());
        abrir("if (" + cond + ")");
        linha(r + " = " + expressao(c.getResultado()) + ";");
        fechar(); abrir("else");
        guarda(n, cs, i+1, r);
        fechar();
    }
    private void main() {
        ADefinicaoFuncao f = sem.getEntrada();
        abrir("int main(void)");
        List<String> args = new ArrayList<>();
        for (PParametro p : f.getParametro()) {
            Tipo t = simbolo(p).tipo;
            if (t == Tipo.NUMERO) args.add(temp(t, "q_ler_numero()"));
            else if (t == Tipo.BOOLEANO) args.add(temp(t, "q_ler_booleano()"));
            else {
                // Entrada de alta ordem: selecionar pelo nome uma funcao global de tipo compativel.
                String escolha = novoTemp();
                linha("char " + escolha + "[256];"); linha("q_token(" + escolha + ");");
                String r = temp(t, "NULL");
                for (Simbolo s : sem.getTabela().global.simbolos().values()) {
                    if (t.equals(s.tipo)) {
                        linha("if (!strcmp(" + escolha + ", \"" + s.nome + "\")) " + r + " = " + nome(s) + ";");
                    }
                }
                linha("if (" + r + " == NULL) q_falha(\"funcao de entrada inexistente ou assinatura incompativel\");");
                args.add(r);
            }
        }
        String r = temp(simbolo(f).tipo.retorno, nome(f) + "(" + String.join(", ", args) + ")");
        linha((simbolo(f).tipo.retorno == Tipo.NUMERO ? "q_imprimir_numero" : "q_imprimir_booleano") + "(" + r + ");");
        linha("return 0;"); fechar();
    }
}
