import type {
  IExecuteFunctions,
  INodeExecutionData,
  INodeType,
  INodeTypeDescription,
  IDataObject,
} from "n8n-workflow";
import { NodeOperationError } from "n8n-workflow";

interface PhaireCredentials {
  litellmUrl: string;
  apiToken: string;
}

/**
 * LLM Completion — call an LLM via LiteLLM (Phaire's governed proxy).
 * The node never accepts provider API keys directly.
 * Model allowlist enforcement is applied by LiteLLM + OPA.
 */
export class LlmCompletion implements INodeType {
  description: INodeTypeDescription = {
    displayName: "Phaire — LLM Completion",
    name: "phaireLlmCompletion",
    group: ["transform"],
    version: 1,
    description: "Call an LLM via Phaire's LiteLLM proxy. No provider API keys — all calls are governed.",
    defaults: { name: "LLM Completion" },
    inputs: ["main"],
    outputs: ["main"],
    credentials: [{ name: "phaireApi", required: true }],
    properties: [
      {
        displayName: "Model",
        name: "model",
        type: "string",
        default: "gemini/gemini-2.0-flash",
        required: true,
        description: "Model identifier supported by LiteLLM (must be in the agent's allowedModels)",
      },
      {
        displayName: "System Prompt",
        name: "systemPrompt",
        type: "string",
        typeOptions: { rows: 4 },
        default: "",
        description: "System instructions for the model",
      },
      {
        displayName: "User Prompt",
        name: "userPrompt",
        type: "string",
        typeOptions: { rows: 4 },
        default: "",
        required: true,
        description: "User message to send to the model",
      },
      {
        displayName: "Max Tokens",
        name: "maxTokens",
        type: "number",
        default: 1024,
      },
      {
        displayName: "Temperature",
        name: "temperature",
        type: "number",
        typeOptions: { minValue: 0, maxValue: 2, numberStepSize: 0.1 },
        default: 0.7,
      },
      {
        displayName: "Agent ID",
        name: "agentId",
        type: "string",
        default: "",
        description: "Agent ID for tracing (from Register Agent output). Optional but recommended.",
      },
    ],
  };

  async execute(this: IExecuteFunctions): Promise<INodeExecutionData[][]> {
    const items = this.getInputData();
    const returnItems: INodeExecutionData[] = [];
    const credentials = (await this.getCredentials("phaireApi")) as PhaireCredentials;

    if (!credentials.litellmUrl) {
      throw new NodeOperationError(this.getNode(), "LiteLLM URL is required in the Phaire credential");
    }

    for (let i = 0; i < items.length; i++) {
      const model = this.getNodeParameter("model", i) as string;
      const systemPrompt = this.getNodeParameter("systemPrompt", i, "") as string;
      const userPrompt = this.getNodeParameter("userPrompt", i) as string;
      const maxTokens = this.getNodeParameter("maxTokens", i, 1024) as number;
      const temperature = this.getNodeParameter("temperature", i, 0.7) as number;
      const agentId = this.getNodeParameter("agentId", i, "") as string;

      const messages: IDataObject[] = [];
      if (systemPrompt) {
        messages.push({ role: "system", content: systemPrompt });
      }
      messages.push({ role: "user", content: userPrompt });

      const headers: Record<string, string> = {
        "Content-Type": "application/json",
        Authorization: `Bearer ${credentials.apiToken}`,
      };
      if (agentId) {
        headers["X-Phaire-Agent-Id"] = agentId;
      }

      const response = await this.helpers.httpRequest({
        method: "POST",
        url: `${credentials.litellmUrl}/chat/completions`,
        headers,
        body: { model, messages, max_tokens: maxTokens, temperature } as IDataObject,
        json: true,
      });

      const result = response as { choices?: Array<{ message?: { content?: string } }> };
      const content = result.choices?.[0]?.message?.content ?? "";

      returnItems.push({
        json: { content, model, ...(response as IDataObject) },
        pairedItem: { item: i },
      });
    }

    return [returnItems];
  }
}
