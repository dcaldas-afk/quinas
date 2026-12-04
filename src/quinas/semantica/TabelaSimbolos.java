package quinas.semantica;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TabelaSimbolos {
    public final Escopo global = new Escopo("global", null);
    private final List<Escopo> escopos = new ArrayList<>();

    public TabelaSimbolos() { escopos.add(global); }

    public Escopo novoEscopo(String nome, Escopo pai) {
        Escopo e = new Escopo(nome, pai);
        escopos.add(e);
        return e;
    }

    public List<Escopo> escopos() { return Collections.unmodifiableList(escopos); }

    public void imprimir(PrintStream out) {
        for (Escopo e : escopos) {
            out.println("Escopo: " + e.nome + (e.pai == null ? "" : " (pai: " + e.pai.nome + ")"));
            for (Simbolo s : e.simbolos().values()) out.println("  " + s);
        }
    }
}
