package com.project.docxtext;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Пакетное преобразование для экспериментов: {@code <файл.docx | папка> <папка для .md>}.
 * Из папки берутся все .docx на любой глубине, структура подпапок сохраняется.
 * Для каждого файла печатается число заглушек и предупреждения.
 */
public final class DocxTextCli {

    private DocxTextCli() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Использование: <файл.docx | папка> <папка для .md>");
            System.exit(2);
        }
        Path input = Path.of(args[0]);
        Path output = Path.of(args[1]);
        List<Path> files;
        if (Files.isDirectory(input)) {
            try (Stream<Path> walk = Files.walk(input)) {
                files = walk.filter(p -> p.toString().toLowerCase().endsWith(".docx"))
                        .filter(p -> !p.getFileName().toString().startsWith("~$"))
                        .sorted()
                        .toList();
            }
        } else {
            files = List.of(input);
        }
        int failed = 0;
        for (Path file : files) {
            Path relative = Files.isDirectory(input) ? input.relativize(file) : file.getFileName();
            Path target = output.resolve(relative.toString().replaceAll("(?i)\\.docx$", ".md"));
            try (InputStream in = Files.newInputStream(file)) {
                DocxText text = DocxToMarkdown.convert(in);
                Files.createDirectories(target.getParent());
                Files.writeString(target, text.markdown(), StandardCharsets.UTF_8);
                System.out.printf("%s: изображений %d, объектов %d%n", relative, text.imageCount(), text.objectCount());
                text.warnings().forEach(w -> System.out.println("  ! " + w));
            } catch (IOException | RuntimeException e) {
                failed++;
                System.out.printf("%s: ОШИБКА %s%n", relative, e);
            }
        }
        System.out.printf("Готово: %d из %d%n", files.size() - failed, files.size());
        if (failed > 0) {
            System.exit(1);
        }
    }
}
