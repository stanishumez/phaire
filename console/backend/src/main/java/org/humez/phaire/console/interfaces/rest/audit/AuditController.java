package org.humez.phaire.console.interfaces.rest.audit;

import org.humez.phaire.console.application.audit.ExportAuditUseCase;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final ExportAuditUseCase exportUseCase;

    public AuditController(ExportAuditUseCase exportUseCase) {
        this.exportUseCase = exportUseCase;
    }

    @GetMapping("/export/hitl")
    public ResponseEntity<byte[]> exportHitl(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] csv = exportUseCase.exportHitlCsv(from, to).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=\"audit-hitl-" + from + "-" + to + ".csv\"")
                .body(csv);
    }

    @GetMapping("/export/agents")
    public ResponseEntity<byte[]> exportAgents(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] csv = exportUseCase.exportAgentsCsv(from, to).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=\"audit-agents-" + from + "-" + to + ".csv\"")
                .body(csv);
    }
}
