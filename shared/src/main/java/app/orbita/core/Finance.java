package app.orbita.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/** Exact decimal arithmetic; no floating point is used for stored money. */
public final class Finance {
    private Finance() {}
    public static String amount(String raw, int decimals) {
        if (raw == null || !raw.matches("[0-9]{1,15}(\\.[0-9]{1,8})?")) throw new IllegalArgumentException("amount");
        BigDecimal n = new BigDecimal(raw).setScale(decimals, RoundingMode.UNNECESSARY);
        if (n.signum() <= 0 || n.precision() > 23) throw new IllegalArgumentException("amount");
        return n.toPlainString();
    }
    public static String date(String raw) {
        LocalDate d = LocalDate.parse(raw);
        if (d.getYear() < 1900 || d.getYear() > 2200) throw new IllegalArgumentException("date");
        return d.toString();
    }
    public static String text(String raw, int max, boolean required) {
        String s = raw == null ? "" : raw.trim();
        if ((required && s.isEmpty()) || s.length() > max || s.indexOf('\0') >= 0) throw new IllegalArgumentException("text");
        return s;
    }
    public static String code(String raw) {
        String s = raw.toUpperCase(Locale.ROOT).trim();
        if (!s.matches("[A-Z]{3,8}")) throw new IllegalArgumentException("currency");
        return s;
    }
    public static String link(String raw) {
        String s = text(raw, 2048, false);
        if (!s.isEmpty()) {
            java.net.URI uri = java.net.URI.create(s);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null)
                throw new IllegalArgumentException("link");
        }
        return s;
    }
    public static String id(String raw) {
        if (raw == null || raw.trim().isEmpty()) return UUID.randomUUID().toString();
        if (!raw.matches("[A-Za-z0-9_-]{1,80}")) throw new IllegalArgumentException("id");
        return raw;
    }
    /** RFC 4180, including quoted newlines, BOM and semicolon-delimited spreadsheet exports. */
    public static List<List<String>> csv(String text) {
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        String first = text.split("\\r?\\n", 2)[0];
        char sep = first.contains(";") && !first.contains(",") ? ';' : ',';
        List<List<String>> rows = new ArrayList<>(); List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder(); boolean quoted = false, closed = false;
        for (int i=0; i<text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i+1<text.length() && text.charAt(i+1)=='"') {field.append('"');i++;} else {quoted=false;closed=true;}
                } else field.append(c);
            } else if (c == '"' && field.length()==0 && !closed) quoted=true;
            else if (c == sep || c=='\n' || c=='\r') {
                row.add(field.toString()); field.setLength(0);closed=false;
                if (c != sep) {if(c=='\r' && i+1<text.length() && text.charAt(i+1)=='\n')i++; if(row.stream().anyMatch(v->!v.trim().isEmpty()))rows.add(row);row=new ArrayList<>();}
            } else {if(closed || c=='"')throw new IllegalArgumentException("csv"); field.append(c);}
            if (field.length()>10000 || rows.size()>50000) throw new IllegalArgumentException("size");
        }
        if (quoted) throw new IllegalArgumentException("csv");
        row.add(field.toString());if(row.stream().anyMatch(v->!v.trim().isEmpty()))rows.add(row);
        return rows;
    }
    public static String csvCell(String s) { return "\""+s.replace("\"","\"\"")+"\""; }
    public static String protect(String s) { return !s.isEmpty() && "=+@-\t\r'".indexOf(s.charAt(0))>=0 ? "'"+s : s; }
    public static String unprotect(String s) {return s.startsWith("'") ? s.substring(1) : s;}
}
