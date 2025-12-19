package com.myframework.util;

public interface JsonConverter {
    String toJson(Object obj);
    String escapeJson(String str);
}