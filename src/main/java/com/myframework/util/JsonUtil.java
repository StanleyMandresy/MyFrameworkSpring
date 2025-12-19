package com.myframework.util;

public class JsonUtil {
    
    private static JsonConverter converter = new SimpleJsonConverter();
    
    // Pour permettre de changer le convertisseur si besoin
    public static void setConverter(JsonConverter newConverter) {
        converter = newConverter;
    }
    
    public static JsonConverter getConverter() {
        return converter;
    }
    
    /**
     * Convertit un objet en JSON
     */
    public static String toJson(Object obj) {
        return converter.toJson(obj);
    }
    
    /**
     * Échappe une chaîne pour JSON
     */
    public static String escapeJson(String str) {
        return converter.escapeJson(str);
    }
    
    /**
     * Vérifie si une chaîne est du JSON valide
     */
    public static boolean isValidJson(String str) {
        if (str == null || str.trim().isEmpty()) {
            return false;
        }
        String trimmed = str.trim();
        return (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
               (trimmed.startsWith("[") && trimmed.endsWith("]"));
    }
    
    /**
     * Formatte un JSON pour l'affichage (indentation)
     */
    public static String prettyPrint(String json) {
        if (!isValidJson(json)) {
            return json;
        }
        
        StringBuilder pretty = new StringBuilder();
        int indentLevel = 0;
        boolean inString = false;
        
        for (char c : json.toCharArray()) {
            switch (c) {
                case '{':
                case '[':
                    pretty.append(c);
                    if (!inString) {
                        pretty.append("\n");
                        indentLevel++;
                        pretty.append(getIndent(indentLevel));
                    }
                    break;
                    
                case '}':
                case ']':
                    if (!inString) {
                        pretty.append("\n");
                        indentLevel--;
                        pretty.append(getIndent(indentLevel));
                    }
                    pretty.append(c);
                    break;
                    
                case ',':
                    pretty.append(c);
                    if (!inString) {
                        pretty.append("\n");
                        pretty.append(getIndent(indentLevel));
                    }
                    break;
                    
                case ':':
                    pretty.append(c);
                    if (!inString) {
                        pretty.append(" ");
                    }
                    break;
                    
                case '"':
                    pretty.append(c);
                    inString = !inString;
                    break;
                    
                default:
                    pretty.append(c);
            }
        }
        
        return pretty.toString();
    }
    
    private static String getIndent(int level) {
        StringBuilder indent = new StringBuilder();
        for (int i = 0; i < level; i++) {
            indent.append("  ");
        }
        return indent.toString();
    }
}