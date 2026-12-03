package io.github.flaxcoder.devnotes.utils;

public class StringManipulation {
    public static String getFileExtension(String nameFile) {
        int dotIndex = nameFile.indexOf('.');
        String extension = nameFile.substring(dotIndex + 1);
        return extension;
    }
}
