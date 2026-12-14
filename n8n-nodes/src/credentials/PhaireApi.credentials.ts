import type { ICredentialType, INodeProperties } from "n8n-workflow";

export class PhaireApi implements ICredentialType {
  name = "phaireApi";
  displayName = "Phaire API";
  documentationUrl = "https://github.com/stanishumez/phaire";
  properties: INodeProperties[] = [
    {
      displayName: "Console URL",
      name: "consoleUrl",
      type: "string",
      default: "http://console-backend.platform.svc.cluster.local:8080",
      description: "Phaire console backend base URL",
    },
    {
      displayName: "MCP Gateway URL",
      name: "gatewayUrl",
      type: "string",
      default: "http://mcp-gateway.platform.svc.cluster.local:3100/mcp",
      description: "MCP Gateway endpoint for tool calls",
    },
    {
      displayName: "LiteLLM URL",
      name: "litellmUrl",
      type: "string",
      default: "http://litellm.platform.svc.cluster.local:4000",
      description: "LiteLLM proxy base URL",
    },
    {
      displayName: "Admin API Token",
      name: "apiToken",
      type: "string",
      typeOptions: { password: true },
      default: "",
      description: "Static bearer token for n8n → Phaire service-to-service auth (N8N_API_TOKEN secret)",
    },
  ];
}
