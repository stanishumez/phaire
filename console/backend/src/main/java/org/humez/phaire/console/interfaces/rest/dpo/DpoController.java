package org.humez.phaire.console.interfaces.rest.dpo;

import org.humez.phaire.console.application.dpo.DpoAgentUseCase;
import org.humez.phaire.console.application.dpo.DpoUserUseCase;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/dpo")
public class DpoController {

    private final DpoAgentUseCase dpoAgent;
    private final DpoUserUseCase dpoUser;

    public DpoController(DpoAgentUseCase dpoAgent, DpoUserUseCase dpoUser) {
        this.dpoAgent = dpoAgent;
        this.dpoUser = dpoUser;
    }

    // ── Agents ────────────────────────────────────────────────────────────────

    @GetMapping("/agents")
    public List<DpoAgentUseCase.AgentPrivacyEntry> listAgents() {
        return dpoAgent.listPrivacyConfig();
    }

    @GetMapping("/agents/{id}/export")
    public ResponseEntity<byte[]> exportAgent(@PathVariable String id) {
        byte[] csv = dpoAgent.exportHitlCsv(id).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=\"dpo-agent-" + id + ".csv\"")
                .body(csv);
    }

    @DeleteMapping("/agents/{id}/purge")
    public ResponseEntity<PurgeAgentResponse> purgeAgent(@PathVariable String id) {
        int deleted = dpoAgent.purgeHitlData(id);
        return ResponseEntity.ok(new PurgeAgentResponse(deleted));
    }

    // ── Users ─────────────────────────────────────────────────────────────────

    @GetMapping("/users")
    public List<DpoUserUseCase.UserPrivacyEntry> listUsers() {
        return dpoUser.listUsers();
    }

    @GetMapping("/users/{id}/export")
    public ResponseEntity<DpoUserUseCase.UserExport> exportUser(@PathVariable String id) {
        return ResponseEntity.ok(dpoUser.exportUserData(id));
    }

    @DeleteMapping("/users/{id}/purge")
    public ResponseEntity<DpoUserUseCase.PurgeResult> purgeUser(@PathVariable String id) {
        return ResponseEntity.ok(dpoUser.purgeUserData(id));
    }

    // ── DTOs ──────────────────────────────────────────────────────────────────

    record PurgeAgentResponse(int deletedHitlRequests) {}
}
