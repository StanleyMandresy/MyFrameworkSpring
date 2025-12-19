package com.myframework.util;


import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;

public class SimpleJsonConverter implements JsonConverter {
    
    @Override
    public String toJson(Object obj) {
        if (obj == null) {
            return "null";
        }
        
        // Chaînes de caractères
        if (obj instanceof String) {
            String str = (String) obj;
            // Vérifier si c'est déjà du JSON
            if (str.trim().startsWith("{") || str.trim().startsWith("[")) {
                return str;
            }
            return "\"" + escapeJson(str) + "\"";
        }
        
        // Nombres et booléens
        if (obj instanceof Number || obj instanceof Boolean) {
            return obj.toString();
        }
        
        // Listes
        if (obj instanceof List) {
            return listToJson((List<?>) obj);
        }
        
        // Maps
        if (obj instanceof Map) {
            return mapToJson((Map<?, ?>) obj);
        }
        
        // Tableaux
        if (obj.getClass().isArray()) {
            return arrayToJson(obj);
        }
        
        // Objets complexes
        return objectToJson(obj);
    }
    
    @Override
    public String escapeJson(String str) {
        if (str == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : str.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }
    
    private String listToJson(List<?> list) {
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        
        for (Object item : list) {
            if (!first) {
                json.append(",");
            }
            json.append(toJson(item));
            first = false;
        }
        
        json.append("]");
        return json.toString();
    }
    
    private String mapToJson(Map<?, ?> map) {
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) {
                json.append(",");
            }
            json.append("\"").append(escapeJson(entry.getKey().toString())).append("\":");
            json.append(toJson(entry.getValue()));
            first = false;
        }
        
        json.append("}");
        return json.toString();
    }
    
    private String arrayToJson(Object array) {
        if (array instanceof Object[]) {
            return listToJson(java.util.Arrays.asList((Object[]) array));
        }
        
        // Pour les tableaux primitifs
        StringBuilder json = new StringBuilder("[");
        
        if (array instanceof int[]) {
            int[] intArray = (int[]) array;
            for (int i = 0; i < intArray.length; i++) {
                if (i > 0) json.append(",");
                json.append(intArray[i]);
            }
        } else if (array instanceof long[]) {
            long[] longArray = (long[]) array;
            for (int i = 0; i < longArray.length; i++) {
                if (i > 0) json.append(",");
                json.append(longArray[i]);
            }
        } else if (array instanceof double[]) {
            double[] doubleArray = (double[]) array;
            for (int i = 0; i < doubleArray.length; i++) {
                if (i > 0) json.append(",");
                json.append(doubleArray[i]);
            }
        } else if (array instanceof boolean[]) {
            boolean[] boolArray = (boolean[]) array;
            for (int i = 0; i < boolArray.length; i++) {
                if (i > 0) json.append(",");
                json.append(boolArray[i]);
            }
        } else if (array instanceof String[]) {
            String[] strArray = (String[]) array;
            for (int i = 0; i < strArray.length; i++) {
                if (i > 0) json.append(",");
                json.append("\"").append(escapeJson(strArray[i])).append("\"");
            }
        }
        
        json.append("]");
        return json.toString();
    }
    
    private String objectToJson(Object obj) {
        try {
            Class<?> clazz = obj.getClass();
            StringBuilder json = new StringBuilder("{");
            boolean firstField = true;
            
            // Parcourir tous les champs (y compris hérités)
            Class<?> currentClass = clazz;
            while (currentClass != null && currentClass != Object.class) {
                Field[] fields = currentClass.getDeclaredFields();
                
                for (Field field : fields) {
                    // Ignorer les champs statiques et synthétiques
                    if (Modifier.isStatic(field.getModifiers()) || 
                        Modifier.isTransient(field.getModifiers()) ||
                        field.isSynthetic()) {
                        continue;
                    }
                    
                    field.setAccessible(true);
                    Object value = field.get(obj);
                    
                    if (value != null) {
                        if (!firstField) {
                            json.append(",");
                        }
                        
                        json.append("\"").append(field.getName()).append("\":");
                        json.append(toJson(value));
                        
                        firstField = false;
                    }
                }
                
                currentClass = currentClass.getSuperclass();
            }
            
            json.append("}");
            return json.toString();
            
        } catch (Exception e) {
            System.err.println("Erreur conversion JSON objet: " + e.getMessage());
            return "{\"error\":\"Erreur de sérialisation\",\"message\":\"" + 
                   escapeJson(e.getMessage()) + "\"}";
        }
    }
}