package quinas.semantica;

import java.io.*;
import java.nio.charset.StandardCharsets;
import quinas.lexer.*;
import quinas.parser.*;
import quinas.node.Start;

/** Entrada de linha de comando separada, preservando o Main grafico. */
public final class SemanticaMain {
    public static void main(String[] args) {
        if (args.length != 1 && !(args.length == 2 && "--tabela".equals(args[1]))) {
            System.err.println("Uso: SemanticaMain arquivo.qui [--tabela]");
            System.exit(4);
        }
        try (PushbackReader leitor = new PushbackReader(new InputStreamReader(
                new FileInputStream(args[0]), StandardCharsets.UTF_8), 4096)) {
            Start raiz = new Parser(new Lexer(leitor)).parse();
            AnalisadorSemantico a = new AnalisadorSemantico();
            boolean ok = a.analisar(raiz);
            if (args.length == 2) a.getTabela().imprimir(System.out);
            for (String erro : a.getErros()) System.err.println(erro);
            System.out.println(ok ? "RESULTADO=SEMANTICO_OK" : "RESULTADO=ERRO_SEMANTICO");
            if (!ok) System.exit(3);
        } catch (LexerException e) {
            System.err.println(e.getMessage()); System.out.println("RESULTADO=ERRO_LEXICO"); System.exit(1);
        } catch (ParserException e) {
            System.err.println(e.getMessage()); System.out.println("RESULTADO=ERRO_SINTATICO"); System.exit(2);
        } catch (Exception e) {
            e.printStackTrace(); System.out.println("RESULTADO=ERRO_EXECUCAO"); System.exit(4);
        }
    }
}
