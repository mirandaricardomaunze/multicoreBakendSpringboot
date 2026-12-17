package mz.multicore.erp.gui.sector.contingency;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import mz.multicore.erp.desktop.config.AtomicJsonFile;
import mz.multicore.erp.desktop.config.DesktopDataDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Last known balance of Material to Pick Up, per company, stored on the computer so the counter can keep
 * issuing provisional slips without a connection ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.1). The write is
 * atomic: it writes to a temporary file and swaps, so a failure midway never leaves the file corrupted.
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

    /** Replaces the company's stored accounts with those that just arrived from the server. */
    public synchronized PickupOfflineSnapshot save(Long companyId, List<PickupOfflineAccount> accounts, LocalDateTime savedAt) {
        if (companyId == null) throw new IllegalArgumentException("Empresa obrigatória para guardar os saldos.");
        PickupOfflineSnapshot snapshot = new PickupOfflineSnapshot(companyId, savedAt, accounts);
        Map<Long, PickupOfflineSnapshot> all = readAll();
        all.put(companyId, snapshot);
        write(all);
        return snapshot;
    }

    /** Company's stored balances, read from the file, without needing the server. */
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
            // They are only copies of the server: an unreadable file is ignored and replaced on the next load.
            log.warn("Saldos de levantamento guardados ilegíveis: {}", e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private void write(Map<Long, PickupOfflineSnapshot> all) {
        try {
            AtomicJsonFile.write(mapper, file, all);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível guardar os saldos de levantamento neste computador.", e);
        }
    }
}
