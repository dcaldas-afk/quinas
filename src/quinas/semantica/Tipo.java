package quinas.semantica;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Tipo declarado na linguagem ou assinatura estrutural de funcao. */
public final class Tipo {
    public enum Categoria { NUMERO, BOOLEANO, FUNCAO, ERRO }
    public static final Tipo NUMERO = new Tipo(Categoria.NUMERO, null, Collections.emptyList());
    public static final Tipo BOOLEANO = new Tipo(Categoria.BOOLEANO, null, Collections.emptyList());
    public static final Tipo ERRO = new Tipo(Categoria.ERRO, null, Collections.emptyList());
    public final Categoria categoria;
    public final Tipo retorno;
    public final List<Tipo> parametros;

    private Tipo(Categoria categoria, Tipo retorno, List<Tipo> parametros) {
        this.categoria = categoria;
        this.retorno = retorno;
        this.parametros = Collections.unmodifiableList(new ArrayList<>(parametros));
    }

    public static Tipo funcao(Tipo retorno, List<Tipo> parametros) {
        return new Tipo(Categoria.FUNCAO, retorno, parametros);
    }

    public boolean aceita(Tipo outro) {
        return this == ERRO || outro == ERRO || equals(outro);
    }

    @Override public boolean equals(Object obj) {
        if (!(obj instanceof Tipo)) return false;
        Tipo t = (Tipo) obj;
        return categoria == t.categoria && Objects.equals(retorno, t.retorno)
            && parametros.equals(t.parametros);
    }

    @Override public int hashCode() { return Objects.hash(categoria, retorno, parametros); }

    @Override public String toString() {
        if (categoria != Categoria.FUNCAO) return categoria.name().toLowerCase(java.util.Locale.ROOT);
        List<String> nomes = new ArrayList<>();
        for (Tipo p : parametros) nomes.add(p.toString());
        return "(" + String.join(", ", nomes) + ") -> " + retorno;
    }
}
