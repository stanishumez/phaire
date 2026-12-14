package org.humez.phaire.console.interfaces.rest.admin;

import org.humez.phaire.console.application.admin.KillSwitchUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class KillSwitchController {

    private final KillSwitchUseCase killSwitch;

    public KillSwitchController(KillSwitchUseCase killSwitch) {
        this.killSwitch = killSwitch;
    }

    record KillSwitchResponse(int suspendedAgents, int disabledTools) {}

    @PostMapping("/kill-switch")
    public ResponseEntity<KillSwitchResponse> activate() {
        KillSwitchUseCase.Result result = killSwitch.execute();
        return ResponseEntity.ok(new KillSwitchResponse(result.suspendedAgents(), result.disabledTools()));
    }
}
