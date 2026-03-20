package com.baseagent.service;

import com.baseagent.model.SystemManifest;
import com.baseagent.model.SystemManifestEntity;
import com.baseagent.repository.SystemManifestRepository;
import com.baseagent.selector.impl.CompositeSystemSelector;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class SystemRegistryService {

    @Value("${agent.systems-dir:./systems}")
    private String systemsDir;

    private final Map<String, SystemManifest> systems = new HashMap<>();
    private final ReadWriteLock systemsLock = new ReentrantReadWriteLock();
    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());
    private final ObjectMapper jsonMapper = new ObjectMapper();
    private final SystemManifestRepository systemManifestRepository;

    @Autowired(required = false)
    @Lazy
    private CompositeSystemSelector systemSelector;

    @PostConstruct
    public void init() {
        loadSystems();
    }

    @Transactional
    public void loadSystems() {
        systemsLock.writeLock().lock();
        try {
            systems.clear();

            List<SystemManifestEntity> persisted = systemManifestRepository.findAll();
            if (!persisted.isEmpty()) {
                persisted.forEach(entity -> systems.put(entity.getId(), toDomain(entity)));
                log.info("Loaded {} systems from database", systems.size());
                return;
            }

            log.info("No systems found in database, fallback to YAML bootstrap");
            List<SystemManifest> yamlSystems = loadSystemsFromYaml();
            if (!yamlSystems.isEmpty()) {
                List<SystemManifestEntity> entities = yamlSystems.stream()
                        .map(this::toEntity)
                        .toList();
                systemManifestRepository.saveAll(entities);
                yamlSystems.forEach(system -> systems.put(system.getId(), system));
                log.info("Imported {} systems from YAML into database", yamlSystems.size());
            }
        } finally {
            systemsLock.writeLock().unlock();
        }
    }

    private List<SystemManifest> loadSystemsFromYaml() {
        List<SystemManifest> loaded = new ArrayList<>();

        Path systemsPath = Paths.get(systemsDir);
        if (!Files.exists(systemsPath)) {
            log.warn("Systems directory not found: {}", systemsPath.toAbsolutePath());
            return loaded;
        }

        // Load systems_guide.yaml
        Path guidePath = systemsPath.resolve("systems_guide.yaml");
        if (Files.exists(guidePath)) {
            try {
                String content = Files.readString(guidePath);
                Map<String, Object> guide = yamlMapper.readValue(content, Map.class);

                // Load systems list
                List<Map<String, Object>> systemsList = (List<Map<String, Object>>) guide.get("systems");
                if (systemsList != null) {
                    for (Map<String, Object> sys : systemsList) {
                        String id = (String) sys.get("id");
                        if (id != null) {
                            SystemManifest manifest = mapToManifest(id, sys);
                            loaded.add(manifest);
                            log.info("Loaded system: {} - {}", id, manifest.getName());
                        }
                    }
                }
            } catch (Exception e) {
                log.error("Failed to load systems_guide.yaml: {}", e.getMessage());
            }
        }

        // Load individual system.yaml files
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(systemsPath, "*/system.yaml")) {
            for (Path dir : stream) {
                String systemId = dir.getParent().getFileName().toString();
                try {
                    String content = Files.readString(dir);
                    Map<String, Object> sys = yamlMapper.readValue(content, Map.class);
                    SystemManifest manifest = mapToManifest(systemId, sys);
                    loaded.add(manifest);
                    log.info("Loaded system from file: {} - {}", systemId, manifest.getName());
                } catch (Exception e) {
                    log.error("Failed to load system.yaml for {}: {}", systemId, e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error("Failed to scan systems directory: {}", e.getMessage());
        }

        Map<String, SystemManifest> deduplicated = new LinkedHashMap<>();
        for (SystemManifest system : loaded) {
            deduplicated.put(system.getId(), system);
        }
        return new ArrayList<>(deduplicated.values());
    }

    private SystemManifest mapToManifest(String id, Map<String, Object> data) {
        return SystemManifest.builder()
                .id(id)
                .name((String) data.getOrDefault("name", id))
                .description((String) data.get("description"))
                .keywords(parseKeywords(data.get("keywords")))
                .mode((String) data.getOrDefault("mode", "http"))
                .endpoint((String) data.get("endpoint"))
                .inputSchema((Map<String, Object>) data.get("input_schema"))
                .outputSchema((Map<String, Object>) data.get("output_schema"))
                .riskLevel((String) data.getOrDefault("risk_level", "low"))
                .outputReviewRequired((Boolean) data.getOrDefault("output_review_required", false))
                .startupCommand((String) data.get("startup_command"))
                .shutdownCommand((String) data.get("shutdown_command"))
                .timeoutSeconds(parseTimeout(data.get("timeout")))
                .build();
    }

    @SuppressWarnings("unchecked")
    private List<String> parseKeywords(Object keywords) {
        if (keywords == null) return Collections.emptyList();
        if (keywords instanceof List) return (List<String>) keywords;
        if (keywords instanceof String) {
            return Arrays.asList(((String) keywords).split(","));
        }
        return Collections.emptyList();
    }

    private Integer parseTimeout(Object timeout) {
        if (timeout == null) return 30;
        if (timeout instanceof Integer) return (Integer) timeout;
        if (timeout instanceof String) return Integer.parseInt((String) timeout);
        return 30;
    }

    public Optional<SystemManifest> getSystem(String id) {
        systemsLock.readLock().lock();
        try {
            return Optional.ofNullable(systems.get(id));
        } finally {
            systemsLock.readLock().unlock();
        }
    }

    public List<SystemManifest> getAllSystems() {
        systemsLock.readLock().lock();
        try {
            return new ArrayList<>(systems.values());
        } finally {
            systemsLock.readLock().unlock();
        }
    }

    @Transactional
    public SystemManifest registerSystem(SystemManifest manifest) {
        systemsLock.writeLock().lock();
        try {
            if (systemManifestRepository.existsById(manifest.getId())) {
                throw new IllegalStateException("System already exists");
            }
            SystemManifestEntity saved = systemManifestRepository.save(toEntity(manifest));
            SystemManifest domain = toDomain(saved);
            systems.put(domain.getId(), domain);
            return domain;
        } finally {
            systemsLock.writeLock().unlock();
        }
    }

    @Transactional
    public SystemManifest updateSystem(String id, SystemManifest manifest) {
        systemsLock.writeLock().lock();
        try {
            if (!systemManifestRepository.existsById(id)) {
                throw new IllegalArgumentException("System not found");
            }
            SystemManifestEntity saved = systemManifestRepository.save(toEntity(manifest));
            SystemManifest domain = toDomain(saved);
            systems.put(domain.getId(), domain);
            return domain;
        } finally {
            systemsLock.writeLock().unlock();
        }
    }

    @Transactional
    public void deleteSystem(String id) {
        systemsLock.writeLock().lock();
        try {
            if (!systemManifestRepository.existsById(id)) {
                throw new IllegalArgumentException("System not found");
            }
            systemManifestRepository.deleteById(id);
            systems.remove(id);
        } finally {
            systemsLock.writeLock().unlock();
        }
    }

    public List<SystemManifest> findByKeyword(String keyword) {
        String lower = keyword.toLowerCase();
        systemsLock.readLock().lock();
        try {
            return systems.values().stream()
                    .filter(sys -> sys.getKeywords() != null && !sys.getKeywords().isEmpty())
                    .filter(sys -> sys.getKeywords().stream()
                            .anyMatch(k -> k.toLowerCase().contains(lower)))
                    .collect(Collectors.toList());
        } finally {
            systemsLock.readLock().unlock();
        }
    }

    /**
     * Select system using LLM-enhanced selector (if available)
     *
     * @param userInput user input/query
     * @return selector response with selected system and confidence
     */
    public SelectorResponse selectSystemWithLLM(String userInput) {
        return selectSystemWithLLM(userInput, null, null);
    }

    /**
     * Select system using LLM-enhanced selector with options
     *
     * @param userInput user input/query
     * @param context optional context for LLM
     * @param riskLevel optional risk level filter
     * @return selector response with selected system and confidence
     */
    public SelectorResponse selectSystemWithLLM(String userInput, String context, String riskLevel) {
        // Try composite selector if available
        if (systemSelector != null) {
            SelectorRequest request = SelectorRequest.builder()
                    .userInput(userInput)
                    .context(context)
                    .riskLevel(riskLevel)
                    .build();
            return systemSelector.select(request);
        }

        // Fallback to simple keyword matching
        return simpleSelect(userInput);
    }

    /**
     * Simple keyword-based selection (fallback)
     */
    private SelectorResponse simpleSelect(String userInput) {
        Optional<SystemManifest> selected = selectSystem(userInput);
        if (selected.isPresent()) {
            return SelectorResponse.success(selected.get(), 0.5, SelectorResponse.SelectionMethod.RULE_BASED);
        }
        return SelectorResponse.error("No system available");
    }

    /**
     * 选择匹配的系统
     * 【修复NPE】返回 Optional 而不是 null
     */
    public Optional<SystemManifest> selectSystem(String userInput) {
        List<SystemManifest> snapshots;
        systemsLock.readLock().lock();
        try {
            if (systems.isEmpty()) {
                log.warn("No systems registered");
                return Optional.empty();
            }
            snapshots = new ArrayList<>(systems.values());
        } finally {
            systemsLock.readLock().unlock();
        }

        // Try LLM selector first if available
        if (systemSelector != null) {
            try {
                SelectorResponse response = selectSystemWithLLM(userInput);
                if (response != null && response.getSelectedSystem() != null) {
                    return Optional.of(response.getSelectedSystem());
                }
            } catch (Exception e) {
                log.warn("LLM selector failed, falling back to keyword: {}", e.getMessage());
            }
        }

        // Fallback to simple keyword matching
        String lower = userInput.toLowerCase();

        // Find by keyword match (with null check for keywords)
        List<SystemManifest> matches = snapshots.stream()
                .filter(sys -> sys.getKeywords() != null && !sys.getKeywords().isEmpty())
                .filter(sys -> sys.getKeywords().stream()
                        .anyMatch(k -> lower.contains(k.toLowerCase())))
                .collect(Collectors.toList());

        if (matches.isEmpty()) {
            // Return first system as default fallback
            return snapshots.stream().findFirst();
        }

        if (matches.size() == 1) {
            return Optional.of(matches.get(0));
        }

        // Multiple matches - return the one with most keyword hits
        return matches.stream()
                .max(Comparator.comparingInt(sys ->
                        (int) sys.getKeywords().stream()
                                .filter(k -> lower.contains(k.toLowerCase()))
                                .count()));
    }

    private SystemManifestEntity toEntity(SystemManifest manifest) {
        return SystemManifestEntity.builder()
                .id(manifest.getId())
                .name(manifest.getName())
                .description(manifest.getDescription())
                .keywordsJson(toJson(manifest.getKeywords()))
                .mode(manifest.getMode() == null ? SystemManifest.MODE_HTTP : manifest.getMode())
                .endpoint(manifest.getEndpoint())
                .inputSchemaJson(toJson(manifest.getInputSchema()))
                .outputSchemaJson(toJson(manifest.getOutputSchema()))
                .riskLevel(manifest.getRiskLevel() == null ? SystemManifest.RISK_LOW : manifest.getRiskLevel())
                .outputReviewRequired(manifest.isOutputReviewRequired())
                .startupCommand(manifest.getStartupCommand())
                .shutdownCommand(manifest.getShutdownCommand())
                .timeoutSeconds(manifest.getTimeoutSeconds() == null ? 30 : manifest.getTimeoutSeconds())
                .build();
    }

    @SuppressWarnings("unchecked")
    private SystemManifest toDomain(SystemManifestEntity entity) {
        return SystemManifest.builder()
                .id(entity.getId())
                .name(entity.getName())
                .description(entity.getDescription())
                .keywords(fromJsonList(entity.getKeywordsJson()))
                .mode(entity.getMode())
                .endpoint(entity.getEndpoint())
                .inputSchema((Map<String, Object>) fromJsonMap(entity.getInputSchemaJson()))
                .outputSchema((Map<String, Object>) fromJsonMap(entity.getOutputSchemaJson()))
                .riskLevel(entity.getRiskLevel())
                .outputReviewRequired(entity.isOutputReviewRequired())
                .startupCommand(entity.getStartupCommand())
                .shutdownCommand(entity.getShutdownCommand())
                .timeoutSeconds(entity.getTimeoutSeconds())
                .build();
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return jsonMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize system manifest JSON field", e);
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return jsonMapper.readValue(json, List.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize keywordsJson, fallback empty list: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return jsonMapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("Failed to deserialize schemaJson, fallback empty map: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }
}
