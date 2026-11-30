package br.com.balaio.community.avaliacao.domain;

import java.util.Locale;
import java.util.regex.Pattern;

public final class NomeDeExibicao {
    public static final int TAMANHO_MAXIMO = 60;
    public static final String PADRAO = "Comprador";

    private static final Pattern ESPACOS = Pattern.compile("\s+");
    private static final Locale PORTUGUES = Locale.forLanguageTag("pt-BR");

    private NomeDeExibicao() {
    }

    public static String reduzir(String nomeCompleto) {
        if (nomeCompleto == null || nomeCompleto.isBlank()) {
            return null;
        }
        String[] partes = ESPACOS.split(nomeCompleto.strip());
        String primeiro = capitalizar(partes[0]);
        if (primeiro.length() > TAMANHO_MAXIMO - 3) {
            primeiro = primeiro.substring(0, TAMANHO_MAXIMO - 3);
        }
        if (partes.length == 1) {
            return primeiro;
        }
        String ultimo = partes[partes.length - 1];
        return primeiro + " " + ultimo.substring(0, ultimo.offsetByCodePoints(0, 1)).toUpperCase(PORTUGUES) + ".";
    }

    public static String paraExibir(String reduzido) {
        return reduzido == null || reduzido.isBlank() ? PADRAO : reduzido;
    }

    private static String capitalizar(String parte) {
        int fimPrimeiraLetra = parte.offsetByCodePoints(0, 1);
        return parte.substring(0, fimPrimeiraLetra).toUpperCase(PORTUGUES)
                + parte.substring(fimPrimeiraLetra).toLowerCase(PORTUGUES);
    }
}
