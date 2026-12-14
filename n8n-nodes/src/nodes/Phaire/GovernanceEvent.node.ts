import type {
  IExecuteFunctions,
  INodeExecutionData,
  INodeType,
  INodeTypeDescription,
  IDataObject,
} from "n8n-workflow";

interface PhaireCredentials {
  consoleUrl: string;
  apiToken: string;
}

/**
 * Governance Event — emit a traceable business event to Phaire.
 * Events are logged for audit trail (Activity view in a future sprint).
 * Use this node to mark significant business decisions in the governance log.
 */
export class GovernanceEvent implements INodeType {
  description: INodeTypeDescription = {
    displayName: "Phaire — Governance Event",
    name: "phaireGovernanceEvent",
    group: ["output"],
    version: 1,
    description: "Emit a governance event for audit trail — contract generated, status changed, decision made…",
    defaults: { name: "Governance Event" },
    inputs: ["main"],
    outputs: ["main"],
    credentials: [{ name: "phaireApi", required: true }],
    properties: [
      {
        displayName: "Event Type",
        name: "eventType",
        type: "string",
        default: "",
        required: true,
        description: "Identifier for the event (e.g. CONTRACT_GENERATED, DECISION_MADE, STATUS_CHANGED)",
      },
      {
        displayName: "Agent ID",
        name: "agentId",
        type: "string",
        default: "",
        description: "Agent that triggered the event (from Register Agent output)",
      },
      {
        displayName: "Metadata (JSON)",
        name: "metadataJson",
        type: "string",
        typeOptions: { rows: 4 },
        default: "{}",
        description: "Additional context for the event (customer ID, document ID, etc.)",
      },
    ],
  };

  async execute(this: IExecuteFunctions): Promise<INodeExecutionData[][]> {
    const items = this.getInputData();
    const returnItems: INodeExecutionData[] = [];
    const credentials = (await this.getCredentials("phaireApi")) as PhaireCredentials;

    for (let i = 0; i < items.length; i++) {
      const eventType = this.getNodeParameter("eventType", i) as string;
      const agentId = this.getNodeParameter("agentId", i, "") as string;
      const metadataRaw = this.getNodeParameter("metadataJson", i, "{}") as string;

      let metadata: IDataObject;
      try {
        metadata = JSON.parse(metadataRaw) as IDataObject;
      } catch {
        metadata = { raw: metadataRaw };
      }

      await this.helpers.httpRequest({
        method: "POST",
        url: `${credentials.consoleUrl}/api/n8n/events`,
        headers: {
          Authorization: `Bearer ${credentials.apiToken}`,
          "Content-Type": "application/json",
        },
        body: { eventType, agentId: agentId || null, metadata } as IDataObject,
        json: true,
      });

      returnItems.push({
        json: { eventType, agentId: agentId || null, emittedAt: new Date().toISOString() } as IDataObject,
        pairedItem: { item: i },
      });
    }

    return [returnItems];
  }
}
