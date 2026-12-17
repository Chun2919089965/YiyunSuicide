package com.github.playersuicide;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;
import java.util.Map;

record Values(String path, Map<?, ?> data) {
    Values(String path, ConfigurationSection section) {
        this(path, section.getValues(true));
    }

    IllegalArgumentException invalid(String key) {
        return new IllegalArgumentException(path + ": invalid or missing " + key);
    }

    Values section(String key) {
        if (data.get(key) instanceof ConfigurationSection section) return new Values(path + "." + key, section);
        throw invalid(key);
    }

    String text(String key, String fallback) {
        Object value = data.get(key);
        if (value == null && fallback != null) return fallback;
        if (value instanceof String text) return text;
        throw invalid(key);
    }

    boolean flag(String key, boolean fallback) {
        Object value = data.get(key);
        if (value == null) return fallback;
        if (value instanceof Boolean flag) return flag;
        throw invalid(key);
    }

    double number(String key, double fallback, double min, double max) {
        Object raw = data.get(key);
        if (raw == null) return fallback;
        if (raw instanceof Number value && value.doubleValue() >= min && value.doubleValue() <= max) {
            return value.doubleValue();
        }
        throw invalid(key);
    }

    int integer(String key, int fallback, int min, int max) {
        double value = number(key, fallback, min, max);
        if ((int) value != value) throw invalid(key);
        return (int) value;
    }

    List<String> strings(String key, List<String> fallback) {
        Object value = data.get(key);
        if (value == null && fallback != null) return fallback;
        if (!(value instanceof List<?> list)) throw invalid(key);
        return list.stream().map(entry -> {
            if (entry instanceof String text) return text;
            throw invalid(key);
        }).toList();
    }

    <T extends Enum<T>> T choice(String key, Class<T> type, String fallback) {
        String name = text(key, fallback).toUpperCase(Locale.ROOT);
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException error) {
            throw invalid(key + " = " + name);
        }
    }
}
