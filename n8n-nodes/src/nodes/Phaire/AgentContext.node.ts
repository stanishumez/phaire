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

/** Retrieve the governance context (status, allowedTools, environment…) for a registered agent. */
export class AgentContext implements INodeType {
  description: INodeTypeDescription = {
    displayName: "Phaire — Agent Context",
    name: "phaireAgentContext",
    group: ["transform"],
    version: 1,
    description: "Retrieve the governance context for this agent — status, allowed tools, environment, risk level.",
    defaults: { name: "Agent Context" },
    inputs: ["main"],
    outputs: ["main"],
    credentials: [{ name: "phaireApi", required: true }],
    properties: [
      {
        displayName: "Technical ID",
        name: "technicalId",
        type: "string",
        default: "",
        required: true,
        description: "The agent's technical identifier (same as in Register Agent)",
      },
    ],
  };

  async execute(this: IExecuteFunctions): Promise<INodeExecutionData[][]> {
    const items = this.getInputData();
    const returnItems: INodeExecutionData[] = [];
    const credentials = (await this.getCredentials("phaireApi")) as PhaireCredentials;

    for (let i = 0; i < items.length; i++) {
      const technicalId = this.getNodeParameter("technicalId", i) as string;

      const response = await this.helpers.httpRequest({
        method: "GET",
        url: `${credentials.consoleUrl}/api/n8n/agents/${encodeURIComponent(technicalId)}`,
        headers: { Authorization: `Bearer ${credentials.apiToken}` },
        json: true,
      });

      returnItems.push({ json: response as IDataObject, pairedItem: { item: i } });
    }

    return [returnItems];
  }
}
