import type {
  IExecuteFunctions,
  INodeExecutionData,
  INodeType,
  INodeTypeDescription,
  IDataObject,
} from "n8n-workflow";
import { NodeOperationError } from "n8n-workflow";

interface PhaireCredentials {
  gatewayUrl: string;
}

/**
 * Tool Call — execute a governed tool via the MCP Gateway.
 * The gateway applies OPA policies, injects secrets, and triggers HITL if required.
 * Never calls a tool server directly.
 */
export class ToolCall implements INodeType {
  description: INodeTypeDescription = {
    displayName: "Phaire — Tool Call",
    name: "phaireToolCall",
    group: ["transform"],
    version: 1,
    description: "Execute a tool via the Phaire MCP Gateway. OPA policies and HITL are applied automatically.",
    defaults: { name: "Tool Call" },
    inputs: ["main"],
    outputs: ["main"],
    credentials: [{ name: "phaireApi", required: true }],
    properties: [
      {
        displayName: "Service Token",
        name: "serviceToken",
        type: "string",
        typeOptions: { password: true },
        default: "",
        required: true,
        description: "Agent service token returned by Register Agent node (agentId → serviceToken)",
      },
      {
        displayName: "Tool Name",
        name: "toolName",
        type: "string",
        default: "",
        required: true,
        description: "Name of the tool to call (must be in the agent's allowedTools)",
      },
      {
        displayName: "Arguments (JSON)",
        name: "argumentsJson",
        type: "string",
        typeOptions: { rows: 4 },
        default: "{}",
        description: "Tool arguments as a JSON object",
      },
    ],
  };

  async execute(this: IExecuteFunctions): Promise<INodeExecutionData[][]> {
    const items = this.getInputData();
    const returnItems: INodeExecutionData[] = [];
    const credentials = (await this.getCredentials("phaireApi")) as PhaireCredentials;

    for (let i = 0; i < items.length; i++) {
      const serviceToken = this.getNodeParameter("serviceToken", i) as string;
      const toolName = this.getNodeParameter("toolName", i) as string;
      const argumentsRaw = this.getNodeParameter("argumentsJson", i, "{}") as string;

      let toolArgs: IDataObject;
      try {
        toolArgs = JSON.parse(argumentsRaw) as IDataObject;
      } catch {
        throw new NodeOperationError(this.getNode(), `Invalid JSON in Arguments: ${argumentsRaw}`, { itemIndex: i });
      }

      const mcpRequest: IDataObject = {
        jsonrpc: "2.0",
        id: 1,
        method: "tools/call",
        params: { name: toolName, arguments: toolArgs },
      };

      const response = await this.helpers.httpRequest({
        method: "POST",
        url: credentials.gatewayUrl,
        headers: {
          Authorization: `Bearer ${serviceToken}`,
          "Content-Type": "application/json",
        },
        body: mcpRequest,
        json: true,
      });

      returnItems.push({ json: response as IDataObject, pairedItem: { item: i } });
    }

    return [returnItems];
  }
}
