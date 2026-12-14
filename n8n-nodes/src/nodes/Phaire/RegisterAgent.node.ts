import type {
  IExecuteFunctions,
  INodeExecutionData,
  INodeType,
  INodeTypeDescription,
  IDataObject,
} from "n8n-workflow";
import { NodeOperationError } from "n8n-workflow";

interface PhaireCredentials {
  consoleUrl: string;
  apiToken: string;
}

/**
 * Register Agent — declare this n8n workflow as a governed agent in Phaire.
 * Idempotent: safe to call on every workflow execution.
 * Returns agentId + serviceToken used by ToolCall and LlmCompletion nodes.
 */
export class RegisterAgent implements INodeType {
  description: INodeTypeDescription = {
    displayName: "Phaire — Register Agent",
    name: "phaireRegisterAgent",
    group: ["transform"],
    version: 1,
    description: "Declare this n8n workflow as a governed agent in Phaire. Returns agentId and serviceToken.",
    defaults: { name: "Register Agent" },
    inputs: ["main"],
    outputs: ["main"],
    credentials: [{ name: "phaireApi", required: true }],
    properties: [
      {
        displayName: "Agent Name",
        name: "agentName",
        type: "string",
        default: "",
        required: true,
        description: "Human-readable name for this agent",
      },
      {
        displayName: "Technical ID",
        name: "technicalId",
        type: "string",
        default: "",
        required: true,
        description: "Unique stable identifier (e.g. workflow slug). Used by the MCP Gateway for resolution.",
      },
      {
        displayName: "Description",
        name: "description",
        type: "string",
        typeOptions: { rows: 3 },
        default: "",
        description: "What this agent does",
      },
      {
        displayName: "Business Owner",
        name: "businessOwner",
        type: "string",
        default: "",
      },
      {
        displayName: "Technical Owner",
        name: "technicalOwner",
        type: "string",
        default: "",
      },
      {
        displayName: "Environment",
        name: "environment",
        type: "options",
        options: [
          { name: "DEV", value: "DEV" },
          { name: "STAGING", value: "STAGING" },
          { name: "PROD", value: "PROD" },
        ],
        default: "DEV",
        required: true,
      },
      {
        displayName: "Risk Level",
        name: "riskLevel",
        type: "options",
        options: [
          { name: "LOW", value: "LOW" },
          { name: "MEDIUM", value: "MEDIUM" },
          { name: "HIGH", value: "HIGH" },
          { name: "CRITICAL", value: "CRITICAL" },
        ],
        default: "LOW",
        required: true,
      },
      {
        displayName: "AI Act Classification",
        name: "aiActClassification",
        type: "options",
        options: [
          { name: "NONE", value: "NONE" },
          { name: "LIMITED", value: "LIMITED" },
          { name: "HIGH_RISK", value: "HIGH_RISK" },
          { name: "PROHIBITED", value: "PROHIBITED" },
        ],
        default: "NONE",
        required: true,
      },
      {
        displayName: "Log Mode",
        name: "logMode",
        type: "options",
        options: [
          { name: "FULL", value: "FULL" },
          { name: "PSEUDONYMISED", value: "PSEUDONYMISED" },
          { name: "METADATA_ONLY", value: "METADATA_ONLY" },
        ],
        default: "METADATA_ONLY",
        required: true,
      },
      {
        displayName: "Log Retention (days)",
        name: "logRetentionDays",
        type: "number",
        default: 90,
      },
      {
        displayName: "Allowed Tools",
        name: "allowedTools",
        type: "string",
        default: "",
        description: "Comma-separated list of tool names this agent is allowed to call",
      },
      {
        displayName: "Allowed Models",
        name: "allowedModels",
        type: "string",
        default: "",
        description: "Comma-separated list of LLM model names this agent is allowed to use",
      },
    ],
  };

  async execute(this: IExecuteFunctions): Promise<INodeExecutionData[][]> {
    const items = this.getInputData();
    const returnItems: INodeExecutionData[] = [];

    const credentials = (await this.getCredentials("phaireApi")) as PhaireCredentials;
    if (!credentials.apiToken) {
      throw new NodeOperationError(this.getNode(), "Admin API Token is required in the Phaire credential");
    }

    for (let i = 0; i < items.length; i++) {
      const allowedToolsRaw = this.getNodeParameter("allowedTools", i, "") as string;
      const allowedModelsRaw = this.getNodeParameter("allowedModels", i, "") as string;

      const body: IDataObject = {
        technicalId: this.getNodeParameter("technicalId", i) as string,
        name: this.getNodeParameter("agentName", i) as string,
        description: this.getNodeParameter("description", i, "") as string,
        businessOwner: this.getNodeParameter("businessOwner", i, "") as string,
        technicalOwner: this.getNodeParameter("technicalOwner", i, "") as string,
        environment: this.getNodeParameter("environment", i) as string,
        riskLevel: this.getNodeParameter("riskLevel", i) as string,
        aiActClassification: this.getNodeParameter("aiActClassification", i) as string,
        logMode: this.getNodeParameter("logMode", i) as string,
        logRetentionDays: this.getNodeParameter("logRetentionDays", i, 90) as number,
        allowedTools: allowedToolsRaw ? allowedToolsRaw.split(",").map((s) => s.trim()).filter(Boolean) : [],
        allowedModels: allowedModelsRaw ? allowedModelsRaw.split(",").map((s) => s.trim()).filter(Boolean) : [],
      };

      const response = await this.helpers.httpRequest({
        method: "POST",
        url: `${credentials.consoleUrl}/api/n8n/agents`,
        headers: {
          Authorization: `Bearer ${credentials.apiToken}`,
          "Content-Type": "application/json",
        },
        body,
        json: true,
      });

      returnItems.push({ json: response as IDataObject, pairedItem: { item: i } });
    }

    return [returnItems];
  }
}
