package io.github.caranguejonabarra.baixa;

import java.util.*;
import org.json.*;

/** O que o yt-dlp achou num link, já separado do jeito que a tela mostra. */
class Video {
    /** Uma linha da lista: o que a pessoa lê e o que o yt-dlp precisa receber. */
    static class Opcao {
        String nome, sobre, formato, junta, converte;
        long tamanho;
        boolean audio, recomendada;
        int lado;
        private double nota;
    }
    String link, json, titulo, autor, capa;
    int segundos, quantos = 1;
    final List<Opcao> opcoes = new ArrayList<>();

    Video(String link, String json) throws JSONException {
        this.link = link;
        this.json = json;
        JSONObject j = new JSONObject(json);
        JSONArray varios = j.optJSONArray("entries");
        JSONObject v = j;
        if (varios != null) {
            v = null;
            quantos = 0;
            for (int i = 0; i < varios.length(); i++) if (varios.optJSONObject(i) != null) { quantos++; if (v == null) v = varios.getJSONObject(i); }
            if (v == null) throw new JSONException("no video");
        }
        titulo = texto(quantos > 1 && !texto(j, "title").isEmpty() ? j : v, "title");
        if (titulo.isEmpty()) titulo = "Vídeo sem título";
        String quem = texto(v, "channel"), site = texto(v, "extractor_key");
        if (quem.isEmpty()) quem = texto(v, "uploader");
        if (site.equals("Generic")) site = texto(v, "webpage_url_domain");
        autor = quem.isEmpty() || quem.equalsIgnoreCase(site) ? site : site.isEmpty() ? quem : quem + " · " + site;
        capa = texto(v, "thumbnail").replaceFirst("^http:", "https:");
        segundos = (int) v.optDouble("duration", 0);
        if (quantos > 1) { autor += " · " + quantos + " vídeos"; varios(); } else um(v);
        if (opcoes.isEmpty()) throw new JSONException("no video");
    }
    int maior() { int m = 0; for (Opcao o : opcoes) m = Math.max(m, o.lado); return m; }
    /** Post com vários vídeos: cada um tem os seus formatos, então só dá para escolher pelo limite. */
    private void varios() {
        for (int h : new int[]{0, 720, 480, 360}) {
            Opcao o = nova(h == 0 ? "Melhor qualidade" : "Até " + h + "p", "MP4 · baixa os " + quantos + " vídeos", h == 0 ? "bv*+ba/b" : "bv*[height<=" + h + "]+ba/b[height<=" + h + "]/b", "mp4/mkv");
            o.recomendada = h == 0;
        }
        mp3(0);
    }
    private Opcao nova(String nome, String sobre, String formato, String junta) {
        Opcao o = new Opcao();
        o.nome = nome; o.sobre = sobre; o.formato = formato; o.junta = junta;
        opcoes.add(o);
        return o;
    }
    private void mp3(long tamanho) {
        Opcao o = nova("MP3", "Só o áudio · toca em tudo", "ba/b", null);
        o.audio = true; o.converte = "mp3"; o.tamanho = tamanho;
    }

    private void um(JSONObject v) {
        JSONArray f = v.optJSONArray("formats");
        if (f == null) f = new JSONArray().put(v);
        // melhor áudio de cada tipo, para somar no tamanho e para a lista de áudio
        Map<String, JSONObject> sons = new LinkedHashMap<>();
        boolean temSom = false;
        for (int i = 0; i < f.length(); i++) {
            JSONObject x = f.optJSONObject(i);
            if (x == null || ruim(x) || semSom(x)) continue;
            temSom = true;
            if (!semImagem(x)) continue;
            JSONObject a = sons.get(texto(x, "ext"));
            if (a == null || nota(x) >= nota(a)) sons.put(texto(x, "ext"), x);
        }
        Map<String, Opcao> melhores = new HashMap<>();
        for (int i = 0; i < f.length(); i++) {
            JSONObject x = f.optJSONObject(i);
            if (x == null || ruim(x) || semImagem(x)) continue;
            String id = texto(x, "format_id"), ext = texto(x, "ext"), cod = texto(x, "vcodec"), tipo = ext.equals("webm") ? "WebM" : ext.toUpperCase(Locale.ROOT), dica = "";
            boolean webm = ext.equals("webm"), h264 = cod.startsWith("avc") || cod.startsWith("h264");
            if (cod.startsWith("av01")) { tipo += " (AV1)"; dica = "para celulares mais novos"; }
            else if (cod.startsWith("hev") || cod.startsWith("hvc")) { tipo += " (H.265)"; dica = "para celulares mais novos"; }
            else if (cod.startsWith("vp")) { tipo += " (VP9)"; dica = "pode não abrir no WhatsApp"; }
            else if (h264) dica = "abre em tudo";
            boolean hdr = texto(x, "dynamic_range").startsWith("HDR") || texto(x, "dynamic_range").equals("DV");
            int w = x.optInt("width"), h = x.optInt("height"), lado = w > 0 && h > 0 ? Math.min(w, h) : Math.max(w, h), fps = (int) Math.round(x.optDouble("fps", 0));
            Opcao o = new Opcao();
            o.lado = lado;
            o.nome = (lado == 0 ? "Vídeo original" : lado + "p" + (fps > 32 ? fps : "")) + (lado >= 4320 ? " 8K" : lado >= 2160 ? " 4K" : "") + (hdr ? " HDR" : "");
            o.sobre = tipo + (dica.isEmpty() ? "" : " · " + dica);
            o.tamanho = tamanho(x, segundos);
            o.nota = nota(x);
            if (semSom(x)) {
                JSONObject a = sons.get(webm ? "webm" : "m4a");
                o.formato = id + (webm ? "+ba[ext=webm]/" : "+ba[ext=m4a]/") + id + "+ba/" + id;
                if (a != null && o.tamanho > 0) o.tamanho += tamanho(a, segundos);
                if (!temSom) o.sobre += " · sem som";
            } else o.formato = id;
            o.formato += "/bv*+ba/b"; // se o link vencer e esse formato sumir, pega o mais parecido
            o.junta = webm ? "webm/mkv" : "mp4/mkv";
            o.recomendada = h264 && lado <= 1080;
            Opcao m = melhores.get(o.nome + o.sobre);
            if (m == null || o.nota >= m.nota) melhores.put(o.nome + o.sobre, o);
        }
        // o mesmo VP9 às vezes vem em MP4 e em WebM; fica só o WebM
        for (Opcao o : new ArrayList<>(melhores.values())) if (o.sobre.startsWith("MP4 (VP9)") && melhores.containsKey(o.nome + o.sobre.replace("MP4", "WebM"))) melhores.remove(o.nome + o.sobre);
        opcoes.addAll(melhores.values());
        // maior primeiro; no mesmo tamanho, primeiro o que abre em tudo
        opcoes.sort((a, b) -> a.lado != b.lado ? b.lado - a.lado : a.recomendada != b.recomendada ? (a.recomendada ? -1 : 1) : (a.nome + a.sobre).compareTo(b.nome + b.sobre));
        boolean ja = false;
        for (Opcao o : opcoes) { o.recomendada &= !ja; ja |= o.recomendada; }
        if (!ja && !opcoes.isEmpty()) opcoes.get(0).recomendada = true;
        opcoes.sort((a, b) -> Boolean.compare(b.recomendada, a.recomendada)); // a recomendada abre a lista

        if (temSom) mp3(segundos * 190_000L / 8);
        for (Map.Entry<String, JSONObject> s : sons.entrySet()) {
            JSONObject x = s.getValue();
            if (s.getKey().equals("mp3") || s.getKey().equals("mp4") && sons.containsKey("m4a")) continue; // repetidos
            int k = (int) Math.round(x.optDouble("abr", x.optDouble("tbr", 0)));
            Opcao o = nova(s.getKey().equals("webm") ? "WebM (Opus)" : s.getKey().toUpperCase(Locale.ROOT), "Só o áudio · original" + (k > 0 ? ", " + k + " kbps" : ""), texto(x, "format_id") + "/ba/b", null);
            o.audio = true;
            o.tamanho = tamanho(x, segundos);
        }
    }

    private static String texto(JSONObject o, String k) { return o.isNull(k) ? "" : o.optString(k).trim(); }
    private static boolean semImagem(JSONObject x) { return texto(x, "vcodec").equals("none"); }
    private static boolean semSom(JSONObject x) { return texto(x, "acodec").equals("none"); }
    private static boolean ruim(JSONObject x) { return semImagem(x) && semSom(x) || x.optBoolean("has_drm") || texto(x, "ext").equals("mhtml") || texto(x, "format_id").isEmpty(); }
    /** Entre versões iguais, prefere o idioma original, depois arquivo inteiro em vez de pedaços, depois a mais nítida. */
    private static double nota(JSONObject x) {
        return x.optDouble("language_preference", -1) * 1e9 - (texto(x, "format_id").endsWith("-drc") ? 1e6 : 0) + (texto(x, "protocol").startsWith("http") ? 1e8 : 0) + x.optDouble("tbr", 0);
    }
    private static long tamanho(JSONObject x, int s) {
        long t = (long) x.optDouble("filesize", 0);
        if (t <= 0) t = (long) x.optDouble("filesize_approx", 0);
        return t > 0 ? t : (long) (x.optDouble("tbr", 0) * 125 * s);
    }
}
