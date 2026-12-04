package quinas.testes;

import java.io.PushbackReader;
import java.io.StringReader;
import quinas.lexer.Lexer;
import quinas.parser.Parser;
import quinas.node.*;
import quinas.semantica.*;
import quinas.semantica.AnalisadorSemantico.FormaNumero;

public final class ValidaAnotacoes {
    private static void exigir(boolean condicao, String msg) {
        if (!condicao) throw new AssertionError(msg);
        System.out.println("[OK] " + msg);
    }
    private static AnalisadorSemantico analisar(String fonte) throws Exception {
        Start raiz = new Parser(new Lexer(new PushbackReader(new StringReader(fonte), 4096))).parse();
        AnalisadorSemantico a = new AnalisadorSemantico();
        if (!a.analisar(raiz)) throw new AssertionError(a.getErros().toString());
        return a;
    }
    public static void main(String[] args) throws Exception {
        AnalisadorSemantico a = analisar("++ [numero Principal[] : [2 + 3,5 . 4]]");
        ASomaExp soma = (ASomaExp) a.getEntrada().getExp();
        AMultiplicacaoExp mult = (AMultiplicacaoExp) soma.getDir();
        exigir(a.getTipo(soma) == Tipo.NUMERO, "Tipo da soma: numero");
        exigir(a.getForma(soma) == FormaNumero.REAL, "Forma da soma: REAL");
        exigir(a.getForma(mult) == FormaNumero.REAL, "Forma da multiplicacao: REAL");
        exigir(a.promoverParaReal(soma.getEsq()), "Promocao do literal 2");
        exigir(a.promoverParaReal(mult.getDir()), "Promocao do literal 4");
        exigir(!a.promoverParaReal(mult.getEsq()), "Literal 3,5 ja e real");

        a = analisar("++ [numero Principal[] : [5 / 2]]");
        ADivisaoExp div = (ADivisaoExp) a.getEntrada().getExp();
        exigir(a.getForma(div) == FormaNumero.REAL, "Divisao real: REAL");
        exigir(a.promoverParaReal(div.getEsq()) && a.promoverParaReal(div.getDir()), "Divisao real promove ambos os inteiros");

        a = analisar("++ [numero Principal[numero xx] : [xx + 1,5]]");
        soma = (ASomaExp) a.getEntrada().getExp();
        exigir(a.getForma(soma.getEsq()) == FormaNumero.DINAMICO, "Forma do parametro desconhecida estaticamente");
        exigir(a.requerPromocaoDinamica(soma), "Promocao dinamica na soma");
        exigir(a.getForma(soma) == FormaNumero.REAL, "Soma com literal real: REAL");

        a = analisar("++ [numero Principal[] : [[[numero AA [2]] [[numero AA [3]] AA]]]]");
        ABlocoExp externo = (ABlocoExp) a.getEntrada().getExp();
        ABlocoExp interno = (ABlocoExp) externo.getExp();
        Simbolo s1 = a.getSimbolo(externo.getDeclaracaoConstante().get(0));
        Simbolo s2 = a.getSimbolo(interno.getDeclaracaoConstante().get(0));
        exigir(s1 != null && s2 != null && s1 != s2, "Sombreamento: dois simbolos distintos");
        exigir(a.getSimbolo(interno.getExp()) == s2, "Referencia vinculada ao AA interno");
        exigir(s1.estaDefinido() && s2.estaDefinido(), "Constantes corretamente definidas");
        System.out.println("RESULTADO=ANOTACOES_OK");
    }
}
