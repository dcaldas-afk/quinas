package quinas.geracaoCodigo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import quinas.lexer.*;
import quinas.parser.*;
import quinas.node.Start;
import quinas.semantica.AnalisadorSemantico;

public final class GeracaoMain {
    public static void main(String[] args) {
        if (args.length != 3 || !"-o".equals(args[1])) {
            System.err.println("Uso: GeracaoMain arquivo.qui -o arquivo.c");
            System.out.println("RESULTADO=ERRO_GERACAO"); System.exit(4);
        }
        try {
            Path fonte = Paths.get(args[0]), saida = Paths.get(args[2]);
            if (fonte.toAbsolutePath().normalize().equals(saida.toAbsolutePath().normalize())
                    || (Files.exists(saida) && Files.isSameFile(fonte, saida)))
                throw new IllegalArgumentException("Entrada e saida devem ser arquivos distintos");
            Start raiz;
            try (PushbackReader leitor = new PushbackReader(Files.newBufferedReader(fonte, StandardCharsets.UTF_8), 4096)) {
                raiz = new Parser(new Lexer(leitor)).parse();
            }
            AnalisadorSemantico a = new AnalisadorSemantico();
            if (!a.analisar(raiz)) {
                for (String e : a.getErros()) System.err.println(e);
                System.out.println("RESULTADO=ERRO_SEMANTICO"); System.exit(3);
            }
            String codigo = new GeradorC(a).gerar(raiz);
            Files.write(saida, codigo.getBytes(StandardCharsets.UTF_8));
            System.out.println("RESULTADO=GERACAO_OK");
        } catch (LexerException e) {
            System.err.println(e.getMessage()); System.out.println("RESULTADO=ERRO_LEXICO"); System.exit(1);
        } catch (ParserException e) {
            System.err.println(e.getMessage()); System.out.println("RESULTADO=ERRO_SINTATICO"); System.exit(2);
        } catch (Exception e) {
            System.err.println(e.getMessage()); System.out.println("RESULTADO=ERRO_GERACAO"); System.exit(4);
        }
    }
}
