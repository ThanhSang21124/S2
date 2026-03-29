package com.example.demoj2ee.util;

import java.text.NumberFormat;
import java.util.Locale;

public class ThymeleafHelper {

    /** Default constructor — Thymeleaf tao instance bang reflection de goi cac public methods. */
    public ThymeleafHelper() {}

    public long round(double value) {
        return Math.round(value);
    }

    public String formatCurrency(double amount) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                .format(amount) + "đ";
    }

    public String escapeJs(String input) {
        if (input == null) return "";
        return input.replace("\\", "\\\\")
                     .replace("'", "\\'")
                     .replace("\n", "\\n")
                     .replace("\r", "");
    }
}
