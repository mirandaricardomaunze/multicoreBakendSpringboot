package mz.multicore.erp.gui.sector.contingency;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import mz.multicore.erp.desktop.config.DesktopDataDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Último saldo conhecido do Material por Levantar, por empresa, guardado no computador para o balcão continuar
 * a emitir talões provisórios sem ligação ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.1). A gravação é
 * atómica: escreve num temporário e troca, para uma falha a meio nunca deixar o ficheiro estragado.
 */
public class PickupOfflineCache {

    private static final Logger log = LoggerFactory.getLogger(PickupOfflineCache.class);
    private static final String FILE_NAME = "pickup_offline_balances.json";

    private final Path file;
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public PickupOfflineCache() {
        this(DesktopDataDirectory.file(FILE_NAME));
    }

    public PickupOfflineCache(Path file) {
        this.file = file;
    }

    /** Substitui as contas guardadas da empresa pelas que acabaram de chegar do servidor. */
    public synchronized PickupOfflineSnapshot save(Long companyId, List<PickupOfflineAccount> accounts, LocalDateTime savedAt) {
        if (companyId == null) throw new IllegalArgumentException("Empresa obrigatória para guardar os saldos.");
        PickupOfflineSnapshot snapshot = new PickupOfflineSnapshot(companyId, savedAt, accounts);
        Map<Long, PickupOfflineSnapshot> all = readAll();
        all.put(companyId, snapshot);
        write(all);
        return snapshot;
    }

    /** Saldos guardados da empresa, lidos do ficheiro, sem precisar do servidor. */
    public synchronized Optional<PickupOfflineSnapshot> find(Long companyId) {
        if (companyId == null) return Optional.empty();
        return Optional.ofNullable(readAll().get(companyId));
    }

    private Map<Long, PickupOfflineSnapshot> readAll() {
        if (!Files.exists(file)) return new LinkedHashMap<>();
        try {
            Map<Long, PickupOfflineSnapshot> stored = mapper.readValue(file.toFile(), new TypeReference<>() {});
            return stored == null ? new LinkedHashMap<>() : new LinkedHashMap<>(stored);
        } catch (IOException e) {
            // São só cópias do servidor: um ficheiro ilegível é ignorado e substituído no próximo carregamento.
            log.warn("Saldos de levantamento guardados ilegíveis: {}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private void write(Map<Long, PickupOfflineSnapshot> all) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            mapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), all);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível guardar os saldos de levantamento neste computador.", e);
        }
    }
}
