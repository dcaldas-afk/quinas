package quinas.semantica;

public final class Simbolo {
    public enum Categoria { FUNCAO, NATIVA, PARAMETRO, PARAMETRO_FUNCIONAL, CONSTANTE }
    public final String nome;
    public final Categoria categoria;
    public final Tipo tipo;
    private boolean definido;

    public Simbolo(String nome, Categoria categoria, Tipo tipo, boolean definido) {
        this.nome = nome;
        this.categoria = categoria;
        this.tipo = tipo;
        this.definido = definido;
    }

    public boolean estaDefinido() { return definido; }
    public void definir() { definido = true; }

    @Override public String toString() {
        return nome + " | " + categoria + " | " + tipo + " | "
            + (definido ? "definido" : "nao definido");
    }
}
