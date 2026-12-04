package quinas.geracaoCodigo;

final class RuntimeC {
    private RuntimeC() {}
    static final String CODIGO =
        "/* Quinas: suporte de execucao numerico e de console (C11/GCC). */\n" +
        "#include <stdbool.h>\n" +
        "#include <stdint.h>\n" +
        "#include <inttypes.h>\n" +
        "#include <stdio.h>\n" +
        "#include <stdlib.h>\n" +
        "#include <math.h>\n" +
        "#include <errno.h>\n" +
        "#include <string.h>\n" +
        "\n" +
        "typedef struct { bool real; union { int64_t i; double r; } v; } QNumero;\n" +
        "\n" +
        "static _Noreturn void q_falha(const char *msg) {\n" +
        "    fprintf(stderr, \"Erro de execucao Quinas: %s\\n\", msg);\n" +
        "    exit(5);\n" +
        "}\n" +
        "static QNumero q_i(int64_t x) { QNumero n; n.real = false; n.v.i = x; return n; }\n" +
        "static QNumero q_r(double x) {\n" +
        "    if (!isfinite(x)) q_falha(\"resultado real fora do dominio ou intervalo\");\n" +
        "    QNumero n; n.real = true; n.v.r = x; return n;\n" +
        "}\n" +
        "static double q_real(QNumero x) { return x.real ? x.v.r : (double)x.v.i; }\n" +
        "static bool q_zero(QNumero x) { return x.real ? x.v.r == 0.0 : x.v.i == 0; }\n" +
        "static QNumero q_soma(QNumero a, QNumero b) {\n" +
        "    if (a.real || b.real) return q_r(q_real(a) + q_real(b));\n" +
        "    int64_t r; if (__builtin_add_overflow(a.v.i, b.v.i, &r)) q_falha(\"overflow inteiro na soma\");\n" +
        "    return q_i(r);\n" +
        "}\n" +
        "static QNumero q_sub(QNumero a, QNumero b) {\n" +
        "    if (a.real || b.real) return q_r(q_real(a) - q_real(b));\n" +
        "    int64_t r; if (__builtin_sub_overflow(a.v.i, b.v.i, &r)) q_falha(\"overflow inteiro na subtracao\");\n" +
        "    return q_i(r);\n" +
        "}\n" +
        "static QNumero q_mult(QNumero a, QNumero b) {\n" +
        "    if (a.real || b.real) return q_r(q_real(a) * q_real(b));\n" +
        "    int64_t r; if (__builtin_mul_overflow(a.v.i, b.v.i, &r)) q_falha(\"overflow inteiro na multiplicacao\");\n" +
        "    return q_i(r);\n" +
        "}\n" +
        "static QNumero q_menos(QNumero a) {\n" +
        "    if (a.real) return q_r(-a.v.r);\n" +
        "    if (a.v.i == INT64_MIN) q_falha(\"overflow inteiro na negacao\");\n" +
        "    return q_i(-a.v.i);\n" +
        "}\n" +
        "static QNumero q_div(QNumero a, QNumero b) {\n" +
        "    if (q_zero(b)) q_falha(\"divisao por zero\");\n" +
        "    return q_r(q_real(a) / q_real(b));\n" +
        "}\n" +
        "static QNumero q_divint(QNumero a, QNumero b) {\n" +
        "    if (q_zero(b)) q_falha(\"divisao por zero\");\n" +
        "    if (!a.real && !b.real) {\n" +
        "        if (a.v.i == INT64_MIN && b.v.i == -1) q_falha(\"overflow na divisao inteira\");\n" +
        "        return q_i(a.v.i / b.v.i);\n" +
        "    }\n" +
        "    double r = trunc(q_real(a) / q_real(b));\n" +
        "    if (!isfinite(r) || r < -0x1p63 || r >= 0x1p63) q_falha(\"divisao inteira fora do intervalo\");\n" +
        "    return q_i((int64_t)r);\n" +
        "}\n" +
        "static QNumero q_resto(QNumero a, QNumero b) {\n" +
        "    if (q_zero(b)) q_falha(\"resto por zero\");\n" +
        "    if (a.real || b.real) return q_r(fmod(q_real(a), q_real(b)));\n" +
        "    if (a.v.i == INT64_MIN && b.v.i == -1) return q_i(0);\n" +
        "    return q_i(a.v.i % b.v.i);\n" +
        "}\n" +
        "static QNumero q_pot(QNumero a, QNumero b) {\n" +
        "    if (a.real || b.real || b.v.i < 0) return q_r(pow(q_real(a), q_real(b)));\n" +
        "    uint64_t e = (uint64_t)b.v.i;\n" +
        "    QNumero r = q_i(1);\n" +
        "    while (e) {\n" +
        "        if (e & 1) r = q_mult(r, a);\n" +
        "        e >>= 1;\n" +
        "        if (e) a = q_mult(a, a);\n" +
        "    }\n" +
        "    return r;\n" +
        "}\n" +
        "static bool q_igual(QNumero a, QNumero b) {\n" +
        "    return a.real || b.real ? q_real(a) == q_real(b) : a.v.i == b.v.i;\n" +
        "}\n" +
        "static bool q_maior(QNumero a, QNumero b) {\n" +
        "    return a.real || b.real ? q_real(a) > q_real(b) : a.v.i > b.v.i;\n" +
        "}\n" +
        "static bool q_menor(QNumero a, QNumero b) {\n" +
        "    return a.real || b.real ? q_real(a) < q_real(b) : a.v.i < b.v.i;\n" +
        "}\n" +
        "static QNumero q_seno(QNumero x) { return q_r(sin(q_real(x))); }\n" +
        "static QNumero q_cosseno(QNumero x) { return q_r(cos(q_real(x))); }\n" +
        "static QNumero q_tangente(QNumero x) { return q_r(tan(q_real(x))); }\n" +
        "static QNumero q_logaritmo(QNumero x) { return q_r(log10(q_real(x))); }\n" +
        "\n" +
        "static void q_token(char buf[256]) {\n" +
        "    if (scanf(\"%255s\", buf) != 1) q_falha(\"entrada ausente\");\n" +
        "    int c = getchar();\n" +
        "    if (c != EOF && c != ' ' && c != '\\t' && c != '\\r' && c != '\\n' && c != '\\v' && c != '\\f')\n" +
        "        q_falha(\"token de entrada longo demais\");\n" +
        "}\n" +
        "static QNumero q_ler_numero(void) {\n" +
        "    char buf[256], *fim;\n" +
        "    q_token(buf);\n" +
        "    for (char *p = buf; *p; ++p) if (*p == ',') *p = '.';\n" +
        "    const char *p = buf;\n" +
        "    bool negativo = *p == '-';\n" +
        "    if (*p == '-' || *p == '+') ++p;\n" +
        "    if (p[0] == '0' && p[1] == 'b') {\n" +
        "        p += 2;\n" +
        "        if (!*p) q_falha(\"numero binario invalido\");\n" +
        "        uint64_t r = 0, lim = (uint64_t)INT64_MAX + (negativo ? 1u : 0u);\n" +
        "        for (; *p; ++p) {\n" +
        "            if (*p != '0' && *p != '1') q_falha(\"numero binario invalido\");\n" +
        "            unsigned d = (unsigned)(*p - '0');\n" +
        "            if (r > (lim - d) / 2) q_falha(\"inteiro de entrada fora do intervalo\");\n" +
        "            r = r * 2 + d;\n" +
        "        }\n" +
        "        if (negativo && r == (uint64_t)INT64_MAX + 1u) return q_i(INT64_MIN);\n" +
        "        return q_i(negativo ? -(int64_t)r : (int64_t)r);\n" +
        "    }\n" +
        "    errno = 0;\n" +
        "    if (strpbrk(buf, \".eE\")) {\n" +
        "        double r = strtod(buf, &fim);\n" +
        "        if (fim == buf || *fim || errno == ERANGE) q_falha(\"numero real de entrada invalido\");\n" +
        "        return q_r(r);\n" +
        "    }\n" +
        "    intmax_t r = strtoimax(buf, &fim, 10);\n" +
        "    if (fim == buf || *fim || errno == ERANGE || r < INT64_MIN || r > INT64_MAX)\n" +
        "        q_falha(\"numero inteiro de entrada invalido\");\n" +
        "    return q_i((int64_t)r);\n" +
        "}\n" +
        "static bool q_ler_booleano(void) {\n" +
        "    char buf[256]; q_token(buf);\n" +
        "    if (!strcmp(buf, \"V\")) return true;\n" +
        "    if (!strcmp(buf, \"F\")) return false;\n" +
        "    q_falha(\"booleano de entrada deve ser V ou F\");\n" +
        "}\n" +
        "static void q_imprimir_numero(QNumero x) {\n" +
        "    if (x.real) printf(\"%.17g\\n\", x.v.r);\n" +
        "    else printf(\"%\" PRId64 \"\\n\", x.v.i);\n" +
        "}\n" +
        "static void q_imprimir_booleano(bool x) { puts(x ? \"V\" : \"F\"); }\n";
}
