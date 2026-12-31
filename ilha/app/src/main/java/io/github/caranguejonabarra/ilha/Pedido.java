package io.github.caranguejonabarra.ilha;

import java.util.regex.*;

/** Reconhece os pedidos de música ("toca Djavan", "pula essa"). Fica no celular: não gasta pergunta do Claude nem precisa de chave. */
class Pedido {
    enum Tipo { TOCA, PAUSA, CONTINUA, PROXIMA, ANTERIOR }
    final Tipo tipo;
    final String busca;
    private Pedido(Tipo t, String b) { tipo = t; busca = b; }

    private static Pattern p(String r) { return Pattern.compile(r, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE); }
    private static final String MUSICA = "(?:m[úu]sica|faixa|som|spotify)";
    private static final Pattern ANTES = p("^(?:(?:por favor|por gentileza|voc[êe]|c[êe]|pode|poderia|consegue|d[áa] pra|d[áa] para|a[íi])[ ,]+)+"),
        DEPOIS = p("(?:[ ,]+(?:por favor|por gentileza|a[íi]|pra mim|para mim|pra gente|agora))+$"),
        PAUSA = p("(?:pausa|pausar|pause|para|pare|parar)(?: (?:a|o|essa|esse|de tocar))?(?: " + MUSICA + ")?"),
        PROXIMA = p("(?:(?:toca|bota|coloca|p[õo]e|vai pra|vai para) )?(?:a )?pr[óo]xima(?: " + MUSICA + ")?|(?:pula|pular|pule|passa|passar|passe)(?: (?:a|de|essa|esse|pra|para)(?: a)?)?(?: pr[óo]xima)?(?: " + MUSICA + ")?|troca (?:a|de|essa) m[úu]sica"),
        ANTERIOR = p("(?:(?:toca|bota|coloca|p[õo]e|volta|voltar|volte)(?: (?:a|pra|para|uma))?(?: a)? )?(?:m[úu]sica )?anterior|(?:volta|voltar|volte) (?:a|uma|essa) m[úu]sica"),
        CONTINUA = p("(?:continua|continuar|continue|despausa|retoma|retomar)(?: (?:a|o|tocando))?(?: (?:a )?" + MUSICA + ")?|(?:solta o som|volta a tocar)|(?:toca|tocar|toque|bota|coloca|p[õo]e)(?: (?:a|o|uma|um))? (?:m[úu]sica|som|spotify)"),
        TOCA = p("(?:toca|tocar|toque|quero (?:ouvir|escutar))(?: a[íi])? (.+)"),
        BOTA = p("(?:bota|botar|bote|coloca|colocar|coloque|p[õo]e|ponha)(?: a[íi])? (.+)"),
        NO_SPOTIFY = p("[ ,]+(?:n[oa]|pel[oa]) spotify\\b"), PRA_TOCAR = p("(?:^|[ ,]+)(?:pra|para) (?:tocar|eu ouvir|ouvir)\\b"),
        ENFEITE = p("^(?:(?:a|o|uma|umas|um|uns|as|os) )?(?:m[úu]sicas?|(?<=um )som|banda)(?: (?:chamad[ao]|d[eoa]s?))? ");

    /** null quando não é pedido de música: aí é pergunta para o Claude. */
    static Pedido de(String t) {
        t = t.trim().replaceAll("[.!?,]+$", "").replaceAll("\\s+", " ");
        t = DEPOIS.matcher(ANTES.matcher(t).replaceFirst("")).replaceFirst("");
        if (PAUSA.matcher(t).matches()) return new Pedido(Tipo.PAUSA, "");
        if (PROXIMA.matcher(t).matches()) return new Pedido(Tipo.PROXIMA, "");
        if (ANTERIOR.matcher(t).matches()) return new Pedido(Tipo.ANTERIOR, "");
        if (CONTINUA.matcher(t).matches()) return new Pedido(Tipo.CONTINUA, "");
        if (t.toLowerCase(java.util.Locale.ROOT).contains("youtube")) return null;
        Matcher m = TOCA.matcher(t);
        boolean toca = m.matches();
        if (!toca) {
            m = BOTA.matcher(t);
            // "coloca" serve para muita coisa: só vale se ficar claro que é música
            if (!m.matches() || !(NO_SPOTIFY.matcher(t).find() || PRA_TOCAR.matcher(t).find() || ENFEITE.matcher(m.group(1)).find())) return null;
        }
        String b = PRA_TOCAR.matcher(NO_SPOTIFY.matcher(m.group(1)).replaceAll("")).replaceAll("").trim();
        b = DEPOIS.matcher(b).replaceFirst("");
        String limpo = ENFEITE.matcher(b + " ").replaceFirst("").trim();
        if (!limpo.isEmpty()) b = limpo;
        return b.isEmpty() ? new Pedido(Tipo.CONTINUA, "") : new Pedido(Tipo.TOCA, b);
    }
}
