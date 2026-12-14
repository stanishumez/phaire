package org.humez.phaire.console.interfaces.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class SetupController {

    @GetMapping(value = "/admin/setup", produces = "text/html;charset=UTF-8")
    @ResponseBody
    public String setupPage() {
        return """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                  <meta charset="UTF-8">
                  <title>Phaire — Setup Admin</title>
                  <style>
                    body { font-family: system-ui, sans-serif; max-width: 420px; margin: 5rem auto; padding: 1.5rem;
                           background: #f8fafc; }
                    .card { background: white; border-radius: 8px; padding: 2rem; box-shadow: 0 1px 4px rgba(0,0,0,.1); }
                    h2 { margin-top: 0; color: #1e293b; }
                    p  { color: #475569; font-size: .9rem; }
                    label { display: block; font-size: .875rem; color: #334155; margin-bottom: .25rem; }
                    input[type=text], input[type=password] {
                      display: block; width: 100%%; box-sizing: border-box;
                      padding: .5rem .75rem; margin-bottom: 1rem;
                      border: 1px solid #cbd5e1; border-radius: 6px; font-size: 1rem; }
                    button { width: 100%%; padding: .6rem; background: #2563eb; color: white;
                             border: none; border-radius: 6px; font-size: 1rem; cursor: pointer; }
                    button:hover { background: #1d4ed8; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <h2>&#x1F511; Enregistrement passkey</h2>
                    <p>Connectez-vous avec le mot de passe admin bootstrap pour accéder à l'enregistrement WebAuthn.</p>
                    <form method="post" action="/admin/setup">
                      <label for="username">Identifiant</label>
                      <input type="text" id="username" name="username" value="admin" autocomplete="username" />
                      <label for="password">Mot de passe</label>
                      <input type="password" id="password" name="password" autocomplete="current-password" />
                      <button type="submit">Continuer →</button>
                    </form>
                  </div>
                </body>
                </html>
                """;
    }
}
