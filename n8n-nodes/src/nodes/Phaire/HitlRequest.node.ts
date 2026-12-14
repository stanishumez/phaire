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
}

interface HitlRequestResponse {
  id: string;
  status: string;
  expiresAt: string;
}

interface HitlStatusResponse {
  id: string;
  status: string;
}

const POLL_INTERVAL_MS = 5_000;
const MAX_POLLS = 720; // 1 hour max wait

/**
 * HITL Request — submit an explicit human-in-the-loop validation request.
 * The node blocks (polls) until the operator approves or rejects in the console.
 * Throws an error if the request expires or is rejected (so n8n error branches handle it).
 */
export class HitlRequest implements INodeType {
  description: INodeTypeDescription = {
    displayName: "Phaire — HITL Request",
    name: "phaireHitlRequest",
    group: ["transform"],
    version: 1,
    description: "Submit a human validation request and wait for the operator decision.",
    defaults: { name: "HITL Request" },
    inputs: ["main"],
    outputs: ["main"],
    credentials: [{ name: "phaireApi", required: true }],
    properties: [
      {
        displayName: "Tool Name",
        name: "toolName",
        type: "string",
        default: "",
        required: true,
        description: "Name of the action requiring human approval",
      },
      {
        displayName: "Arguments (JSON)",
        name: "argumentsJson",
        type: "string",
        typeOptions: { rows: 4 },
        default: "{}",
        description: "Arguments to display to the operator for review",
      },
      {
        displayName: "Agent Service Account",
        name: "agentServiceAccount",
        type: "string",
        default: "n8n-workflow",
        description: "Agent identifier shown in the HITL queue",
      },
      {
        displayName: "Agent ID",
        name: "agentId",
        type: "string",
        default: "",
        description: "Agent ID for governance context (from Register Agent output)",
      },
      {
        displayName: "Environment",
        name: "environment",
        type: "options",
        options: [
          { name: "DEV", value: "DEV" },
          { name: "STAGING", value: "STAGING" },
          { name: "PRODUCTION", value: "PRODUCTION" },
        ],
        default: "DEV",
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
      },
    ],
  };

  async execute(this: IExecuteFunctions): Promise<INodeExecutionData[][]> {
    const items = this.getInputData();
    const returnItems: INodeExecutionData[] = [];
    const credentials = (await this.getCredentials("phaireApi")) as PhaireCredentials;

    for (let i = 0; i < items.length; i++) {
      const toolName = this.getNodeParameter("toolName", i) as string;
      const argumentsRaw = this.getNodeParameter("argumentsJson", i, "{}") as string;
      const agentServiceAccount = this.getNodeParameter("agentServiceAccount", i) as string;
      const agentId = this.getNodeParameter("agentId", i, "") as string;
      const environment = this.getNodeParameter("environment", i) as string;
      const riskLevel = this.getNodeParameter("riskLevel", i) as string;

      try {
        JSON.parse(argumentsRaw);
      } catch {
        throw new NodeOperationError(this.getNode(), `Invalid JSON in Arguments: ${argumentsRaw}`, { itemIndex: i });
      }

      // Submit HITL request (permitAll endpoint, protected by NetworkPolicy)
      const hitlResponse = (await this.helpers.httpRequest({
        method: "POST",
        url: `${credentials.consoleUrl}/api/hitl/requests`,
        headers: { "Content-Type": "application/json" },
        body: {
          toolName,
          argumentsJson: argumentsRaw,
          agentServiceAccount,
          agentId: agentId || null,
          environment,
          riskLevel,
        } as IDataObject,
        json: true,
      })) as HitlRequestResponse;

      const requestId = hitlResponse.id;
      let status = hitlResponse.status;
      let polls = 0;

      // Poll until a final decision (APPROVED / REJECTED / EXPIRED)
      while (status === "PENDING" && polls < MAX_POLLS) {
        await new Promise<void>((resolve) => setTimeout(resolve, POLL_INTERVAL_MS));
        const current = (await this.helpers.httpRequest({
          method: "GET",
          url: `${credentials.consoleUrl}/api/hitl/requests/${requestId}`,
          json: true,
        })) as HitlStatusResponse;
        status = current.status;
        polls++;
      }

      if (status !== "APPROVED") {
        throw new NodeOperationError(
          this.getNode(),
          `HITL request ${requestId} ended with status ${status}`,
          { itemIndex: i },
        );
      }

      returnItems.push({
        json: { id: requestId, status, toolName } as IDataObject,
        pairedItem: { item: i },
      });
    }

    return [returnItems];
  }
}
