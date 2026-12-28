package com.project.aireview.content;

import com.project.aireview.ReviewFailedException;
import com.project.aireview.ServiceUnavailableException;
import com.project.docxtext.DocxToMarkdown;
import com.project.review.ReviewTask.TaskFile;
import com.project.storage.FileStorage;
import com.project.storage.FileStorageException;
import com.project.storage.StoredFileNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Собирает текст работы из её файлов: отчёты Word и файлы с кодом. Остальные перечисляются как непрочитанные.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkReader {

    /** Больше в окно модели вместе с правилами и ответом не поместится, а обрезать работу нельзя: «пропадут» части решения. */
    static final int MAX_CHARS = 100_000;

    private static final long MAX_DOCX_BYTES = 50 * 1024 * 1024;
    private static final long MAX_TEXT_BYTES = 1024 * 1024;

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "txt", "md", "tex", "csv", "puml",
            "java", "kt", "kts", "gradle", "py", "ipynb", "c", "h", "cpp", "hpp", "cs", "go", "rs", "php", "rb", "swift",
            "pas", "r", "m", "asm", "js", "jsx", "ts", "tsx", "vue", "html", "htm", "css", "scss", "json", "xml", "yaml",
            "yml", "toml", "properties", "sql", "sh");

    private final FileStorage storage;

    /**
     * @throws ReviewFailedException       если читать нечего или работа слишком большая
     * @throws ServiceUnavailableException если недоступно хранилище
     */
    public Work read(List<TaskFile> files) {
        StringBuilder text = new StringBuilder();
        List<String> unread = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (TaskFile file : files) {
            String content = readFile(file);
            if (content == null || content.isBlank()) {
                unread.add(file.name());
                continue;
            }
            text.append("=== Файл: ").append(file.name()).append(" ===\n").append(content.strip()).append("\n\n");
        }
        if (text.isEmpty()) {
            throw ReviewFailedException.permanent("В решении нет файлов, текст которых можно прочитать: нужны .docx или файлы с кодом.");
        }
        String clean = Sanitizer.clean(text.toString(), warnings);
        if (clean.length() > MAX_CHARS) {
            throw ReviewFailedException.permanent("Работа слишком большая для проверки моделью.");
        }
        return new Work(clean, unread, warnings);
    }

    /**
     * @return текст файла или {@code null}, если прочитать его нельзя
     */
    private String readFile(TaskFile file) {
        String extension = file.name().substring(file.name().lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        boolean docx = extension.equals("docx");
        if (!docx && !TEXT_EXTENSIONS.contains(extension)) {
            return null;
        }
        try {
            Resource resource = storage.load(file.key());
            if (resource.contentLength() > (docx ? MAX_DOCX_BYTES : MAX_TEXT_BYTES)) {
                return null;
            }
            try (InputStream stream = resource.getInputStream()) {
                byte[] bytes = stream.readAllBytes();
                return docx ? readDocx(bytes, file) : decode(bytes);
            }
        } catch (StoredFileNotFoundException e) {
            log.warn("Submission file is missing: {}", file.key());
            return null;
        } catch (FileStorageException | IOException e) {
            throw new ServiceUnavailableException("Хранилище файлов недоступно.", e);
        }
    }

    /**
     * Повреждённый или поддельный документ — не повод останавливать проверку остальных файлов.
     */
    private static String readDocx(byte[] bytes, TaskFile file) {
        try {
            return DocxToMarkdown.convert(new ByteArrayInputStream(bytes)).markdown();
        } catch (IOException | RuntimeException e) {
            log.warn("Cannot read document {}", file.key(), e);
            return null;
        }
    }

    /** Старые среды разработки на Windows сохраняют код не в UTF-8. */
    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1251"));
        }
    }
}
