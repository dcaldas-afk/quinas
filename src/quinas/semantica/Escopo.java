package quinas.semantica;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Escopo {
    public final String nome;
    public final Escopo pai;
    private final Map<String, Simbolo> simbolos = new LinkedHashMap<>();

    public Escopo(String nome, Escopo pai) { this.nome = nome; this.pai = pai; }

    public boolean declarar(Simbolo simbolo) {
        if (simbolos.containsKey(simbolo.nome)) return false;
        simbolos.put(simbolo.nome, simbolo);
        return true;
    }

    public Simbolo buscarLocal(String nome) { return simbolos.get(nome); }

    public Simbolo buscar(String nome) {
        Simbolo s = buscarLocal(nome);
        return s != null ? s : pai == null ? null : pai.buscar(nome);
    }

    public Map<String, Simbolo> simbolos() { return Collections.unmodifiableMap(simbolos); }
}
