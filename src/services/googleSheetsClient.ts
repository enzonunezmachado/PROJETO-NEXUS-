import { getTodayIso } from '../data/seedData';
import type { CrmLead } from '../types/kairo';

const SHEETS_API_BASE = 'https://sheets.googleapis.com/v4/spreadsheets';

export class SheetsAuthError extends Error {
  status: number;
  constructor(message: string, status = 401) {
    super(message);
    this.name = 'SheetsAuthError';
    this.status = status;
  }
}

export interface SheetTabMeta {
  sheetId: number;
  title: string;
  rowCount: number;
  columnCount: number;
}

export interface SpreadsheetMeta {
  spreadsheetId: string;
  title: string;
  tabs: SheetTabMeta[];
}

export interface SheetColumnMap {
  headers: string[];
  companyCol: number;
  nameCol: number;
  contactCol: number;
  stageCol: number;
  valueCol: number;
  followUpCol: number;
  notesCol: number;
  siteUrlCol: number;
  anchorCol: number;
  anchorHeader: string;
  stageDropdownOptions: string[];
}

export interface SheetRowBinding {
  spreadsheetId: string;
  spreadsheetTitle: string;
  tabTitle: string;
  rowNumber: number; // 1-indexed spreadsheet row (>= 2)
  anchorCol: number;
  anchorHeader: string;
  anchorValue: string;
  rawStageText: string;
  lastSyncedAt: string;
}

export interface ParsedSheetLeadRow {
  lead: Omit<CrmLead, 'id'>;
  binding: SheetRowBinding;
}

export interface AnchorVerificationFailure {
  ok: false;
  blockedByAnchorMismatch: true;
  rowNumber: number;
  anchorHeader: string;
  expectedAnchor: string;
  actualAnchor: string;
}

export interface AnchorWriteSuccess {
  ok: true;
  updatedRange: string;
  rowNumber: number;
}

export type SheetRowWriteResult = AnchorWriteSuccess | AnchorVerificationFailure;

export function extractSpreadsheetId(input: string): string | null {
  const trimmed = input.trim();
  if (!trimmed) return null;
  const urlMatch = trimmed.match(/\/spreadsheets\/d\/([a-zA-Z0-9-_]+)/);
  if (urlMatch?.[1]) return urlMatch[1];
  // Accept bare Google Sheets ID (typically 25–60 url-safe chars)
  if (/^[a-zA-Z0-9-_]{20,80}$/.test(trimmed)) return trimmed;
  return null;
}

export function columnIndexToLetter(index: number): string {
  let n = Math.max(0, index);
  let result = '';
  while (n >= 0) {
    result = String.fromCharCode((n % 26) + 65) + result;
    n = Math.floor(n / 26) - 1;
  }
  return result;
}

function escapeTabTitle(tabTitle: string): string {
  return `'${tabTitle.replace(/'/g, "''")}'`;
}

function normalizeText(value: string): string {
  return value
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');
}

function parseCurrencyBRL(raw: string | undefined): number {
  if (!raw) return 1500;
  const cleaned = raw.replace(/[R$\s]/g, '');
  // Handle Brazilian formatting (e.g. 1.500,00 -> 1500.00)
  const normalized =
    cleaned.includes(',') && cleaned.includes('.')
      ? cleaned.replace(/\./g, '').replace(',', '.')
      : cleaned.includes(',')
      ? cleaned.replace(',', '.')
      : cleaned;
  const val = Number(normalized.replace(/[^0-9.-]/g, ''));
  return Number.isFinite(val) && val > 0 ? val : 1500;
}

export function parseStageFromSheetText(raw: string | undefined): CrmLead['stage'] {
  const norm = normalizeText(raw || '');
  if (!norm) return 'new';
  if (
    norm.includes('fechad') ||
    norm.includes('ganh') ||
    norm.includes('closed') ||
    norm.includes('won') ||
    norm.includes('pago') ||
    norm.includes('conclu') ||
    norm.includes('entreg')
  ) {
    return 'closed';
  }
  if (
    norm.includes('site') ||
    norm.includes('cria') ||
    norm.includes('produc') ||
    norm.includes('desenvolv') ||
    norm.includes('building') ||
    norm.includes('sgs') ||
    norm.includes('andamento')
  ) {
    return 'building';
  }
  if (
    norm.includes('follow') ||
    norm.includes('retorno') ||
    norm.includes('proposta') ||
    norm.includes('negocia') ||
    norm.includes('contato') ||
    norm.includes('aguard')
  ) {
    return 'followup';
  }
  return 'new';
}

export function suggestStageSheetLabel(
  stage: CrmLead['stage'],
  dropdownOptions: string[]
): string {
  if (dropdownOptions.length > 0) {
    const matching = dropdownOptions.find((opt) => parseStageFromSheetText(opt) === stage);
    if (matching) return matching;
  }
  switch (stage) {
    case 'new':
      return 'Novo Lead';
    case 'followup':
      return 'Follow-up';
    case 'building':
      return 'Site em Criação';
    case 'closed':
      return 'Fechado';
  }
}

async function sheetsFetch<T>(url: string, accessToken: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, {
    ...init,
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
      ...(init?.headers ?? {}),
    },
  });

  if (res.status === 401) {
    throw new SheetsAuthError(
      'Sessão do Google Sheets expirou (~1h). Reconecte para continuar.',
      401
    );
  }

  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const apiMsg =
      (data as { error?: { message?: string } })?.error?.message ||
      `Erro HTTP ${res.status} ao acessar o Google Sheets.`;
    if (res.status === 403 && /insufficient|scope|auth|permission/i.test(apiMsg)) {
      throw new SheetsAuthError(
        'Sem permissão nesta planilha ou escopo pendente. Verifique o acesso da conta Google.',
        403
      );
    }
    throw new Error(apiMsg);
  }
  return data as T;
}

export async function fetchSpreadsheetMetadata(
  spreadsheetId: string,
  accessToken: string
): Promise<SpreadsheetMeta> {
  const fields = encodeURIComponent(
    'properties.title,sheets(properties(sheetId,title,gridProperties(rowCount,columnCount)))'
  );
  const data = await sheetsFetch<{
    properties?: { title?: string };
    sheets?: Array<{
      properties?: {
        sheetId?: number;
        title?: string;
        gridProperties?: { rowCount?: number; columnCount?: number };
      };
    }>;
  }>(`${SHEETS_API_BASE}/${spreadsheetId}?includeGridData=false&fields=${fields}`, accessToken);

  const tabs: SheetTabMeta[] = (data.sheets || [])
    .map((s) => ({
      sheetId: s.properties?.sheetId ?? 0,
      title: s.properties?.title || 'Aba',
      rowCount: s.properties?.gridProperties?.rowCount ?? 100,
      columnCount: s.properties?.gridProperties?.columnCount ?? 26,
    }))
    .filter((t) => Boolean(t.title));

  return {
    spreadsheetId,
    title: data.properties?.title || 'Planilha Google Sheets',
    tabs,
  };
}

async function fetchTabDropdownValidations(
  spreadsheetId: string,
  tabTitle: string,
  accessToken: string
): Promise<Record<number, string[]>> {
  const range = encodeURIComponent(`${escapeTabTitle(tabTitle)}!A2:Z25`);
  const fields = encodeURIComponent(
    'sheets(data(rowData(values(dataValidation(condition(type,values(userEnteredValue)))))))'
  );
  try {
    const data = await sheetsFetch<{
      sheets?: Array<{
        data?: Array<{
          rowData?: Array<{
            values?: Array<{
              dataValidation?: {
                condition?: {
                  type?: string;
                  values?: Array<{ userEnteredValue?: string }>;
                };
              };
            }>;
          }>;
        }>;
      }>;
    }>(
      `${SHEETS_API_BASE}/${spreadsheetId}?ranges=${range}&includeGridData=true&fields=${fields}`,
      accessToken
    );

    const dropdownsByCol: Record<number, string[]> = {};
    const rows = data.sheets?.[0]?.data?.[0]?.rowData || [];
    for (const row of rows) {
      const cells = row.values || [];
      cells.forEach((cell, colIdx) => {
        if (dropdownsByCol[colIdx]) return;
        const cond = cell?.dataValidation?.condition;
        if (cond?.type === 'ONE_OF_LIST' && Array.isArray(cond.values)) {
          const vals = cond.values
            .map((v) => v.userEnteredValue?.trim() || '')
            .filter(Boolean);
          if (vals.length > 0) {
            dropdownsByCol[colIdx] = vals;
          }
        }
      });
    }
    return dropdownsByCol;
  } catch {
    return {};
  }
}

function detectColumns(
  rawHeaders: string[],
  dropdownsByCol: Record<number, string[]>
): SheetColumnMap {
  const normalized = rawHeaders.map((h) => normalizeText(h));
  const findCol = (keywords: string[]) =>
    normalized.findIndex((h) => keywords.some((kw) => h.includes(kw)));

  const companyCol = findCol(['empresa', 'company', 'negocio', 'loja', 'clinica', 'marca', 'estabelecimento']);
  const nameCol = findCol(['nome', 'name', 'contato', 'lead', 'cliente', 'responsavel']);
  const contactCol = findCol(['whats', 'tel', 'fone', 'celular', 'email', 'e-mail', 'instagram', 'contato']);
  let stageCol = findCol(['status', 'etapa', 'estagio', 'funil', 'situacao', 'fase', 'stage']);
  const valueCol = findCol(['valor', 'preco', 'orcamento', 'ticket', 'receita', 'value']);
  const followUpCol = findCol(['follow', 'retorno', 'proximo', 'data', 'agend']);
  const notesCol = findCol(['obs', 'nota', 'coment', 'detalh', 'resumo', 'descri', 'contexto']);
  const siteUrlCol = findCol(['site', 'url', 'link', 'dominio', 'sgs']);

  // Fallback if stage column wasn't named explicitly but has a dropdown list
  if (stageCol < 0) {
    const dropdownCol = Object.keys(dropdownsByCol)
      .map(Number)
      .find((col) => dropdownsByCol[col].length >= 2);
    if (dropdownCol !== undefined) {
      stageCol = dropdownCol;
    }
  }

  // Anchor column: prioritize company, then name, then contact, then column 0
  const anchorCol =
    companyCol >= 0 ? companyCol : nameCol >= 0 ? nameCol : contactCol >= 0 ? contactCol : 0;
  const anchorHeader = rawHeaders[anchorCol]?.trim() || `Coluna ${columnIndexToLetter(anchorCol)}`;
  const stageDropdownOptions = stageCol >= 0 ? dropdownsByCol[stageCol] || [] : [];

  return {
    headers: rawHeaders,
    companyCol,
    nameCol,
    contactCol: contactCol === nameCol ? -1 : contactCol,
    stageCol,
    valueCol,
    followUpCol,
    notesCol,
    siteUrlCol,
    anchorCol,
    anchorHeader,
    stageDropdownOptions,
  };
}

export async function fetchSheetTabLeads(
  spreadsheetId: string,
  spreadsheetTitle: string,
  tabTitle: string,
  accessToken: string
): Promise<{
  schema: SheetColumnMap;
  rows: ParsedSheetLeadRow[];
}> {
  const range = encodeURIComponent(`${escapeTabTitle(tabTitle)}!A1:Z200`);
  const [valuesRes, dropdownsByCol] = await Promise.all([
    sheetsFetch<{ values?: string[][] }>(
      `${SHEETS_API_BASE}/${spreadsheetId}/values/${range}?valueRenderOption=FORMATTED_VALUE`,
      accessToken
    ),
    fetchTabDropdownValidations(spreadsheetId, tabTitle, accessToken),
  ]);

  const rawRows = valuesRes.values || [];
  if (rawRows.length === 0) {
    return {
      schema: detectColumns(['Empresa', 'Contato', 'WhatsApp', 'Status', 'Valor', 'Observações'], {}),
      rows: [],
    };
  }

  const headers = rawRows[0].map((h) => String(h || '').trim());
  const schema = detectColumns(headers, dropdownsByCol);
  const nowIso = new Date().toISOString();
  const today = getTodayIso(0);

  const parsed: ParsedSheetLeadRow[] = [];
  for (let i = 1; i < rawRows.length; i++) {
    const cols = rawRows[i] || [];
    const hasContent = cols.some((c) => String(c || '').trim().length > 0);
    if (!hasContent) continue;

    const getCell = (idx: number) => (idx >= 0 ? String(cols[idx] || '').trim() : '');
    const companyRaw = getCell(schema.companyCol >= 0 ? schema.companyCol : 0);
    const nameRaw = getCell(schema.nameCol >= 0 ? schema.nameCol : schema.companyCol === 0 ? 1 : 0);
    const company = companyRaw || nameRaw || `Lead linha ${i + 1}`;
    const name = nameRaw || companyRaw || 'Contato';
    const contact = getCell(schema.contactCol) || 'Via Google Sheets';
    const rawStageText = getCell(schema.stageCol);
    const stage = parseStageFromSheetText(rawStageText);
    const valueEstimate = parseCurrencyBRL(getCell(schema.valueCol));
    const nextFollowUp = getCell(schema.followUpCol) || today;
    const notes = getCell(schema.notesCol) || '';
    const siteUrl = getCell(schema.siteUrlCol) || undefined;
    const anchorValue = getCell(schema.anchorCol) || company;

    parsed.push({
      lead: {
        name,
        company,
        contact,
        stage,
        valueEstimate,
        nextFollowUp,
        notes,
        siteUrl,
      },
      binding: {
        spreadsheetId,
        spreadsheetTitle,
        tabTitle,
        rowNumber: i + 1, // 1-indexed spreadsheet row
        anchorCol: schema.anchorCol,
        anchorHeader: schema.anchorHeader,
        anchorValue,
        rawStageText,
        lastSyncedAt: nowIso,
      },
    });
  }

  return { schema, rows: parsed };
}

/**
 * Mandatory anchor-column verification before writing an edit to an existing row.
 * Prevents silent corruption if the spreadsheet was sorted or edited externally.
 * Uses valueInputOption=USER_ENTERED to preserve PT-BR date/currency formatting and dropdowns.
 */
export async function verifyAndUpdateSheetLeadRow(params: {
  accessToken: string;
  binding: SheetRowBinding;
  schema: SheetColumnMap;
  nextStageLabel: string;
  nextNotes?: string;
  nextFollowUp?: string;
}): Promise<SheetRowWriteResult> {
  const { accessToken, binding, schema, nextStageLabel, nextNotes, nextFollowUp } = params;
  const maxColIndex = Math.max(
    schema.headers.length - 1,
    schema.anchorCol,
    schema.stageCol,
    schema.notesCol,
    schema.followUpCol,
    4
  );
  const lastColLetter = columnIndexToLetter(maxColIndex);
  const rowRangeRaw = `${escapeTabTitle(binding.tabTitle)}!A${binding.rowNumber}:${lastColLetter}${binding.rowNumber}`;
  const rowRangeEncoded = encodeURIComponent(rowRangeRaw);

  // Step 1: Re-read the live row directly from Google Sheets
  const liveRes = await sheetsFetch<{ values?: string[][] }>(
    `${SHEETS_API_BASE}/${binding.spreadsheetId}/values/${rowRangeEncoded}?valueRenderOption=FORMATTED_VALUE`,
    accessToken
  );

  const liveRow = [...(liveRes.values?.[0] || [])];
  const liveAnchor = String(liveRow[binding.anchorCol] ?? '').trim();

  // Step 2: Compare live anchor column with the expected anchor captured at sync time
  if (normalizeText(liveAnchor) !== normalizeText(binding.anchorValue)) {
    return {
      ok: false,
      blockedByAnchorMismatch: true,
      rowNumber: binding.rowNumber,
      anchorHeader: binding.anchorHeader,
      expectedAnchor: binding.anchorValue,
      actualAnchor: liveAnchor || '(célula vazia)',
    };
  }

  // Step 3: Preserve all existing columns and update ONLY the targeted cells
  while (liveRow.length <= maxColIndex) {
    liveRow.push('');
  }
  if (schema.stageCol >= 0) {
    liveRow[schema.stageCol] = nextStageLabel;
  }
  if (nextNotes !== undefined && schema.notesCol >= 0) {
    liveRow[schema.notesCol] = nextNotes;
  }
  if (nextFollowUp !== undefined && schema.followUpCol >= 0) {
    liveRow[schema.followUpCol] = nextFollowUp;
  }

  const updateRes = await sheetsFetch<{ updatedRange?: string }>(
    `${SHEETS_API_BASE}/${binding.spreadsheetId}/values/${rowRangeEncoded}?valueInputOption=USER_ENTERED`,
    accessToken,
    {
      method: 'PUT',
      body: JSON.stringify({
        range: rowRangeRaw,
        majorDimension: 'ROWS',
        values: [liveRow],
      }),
    }
  );

  return {
    ok: true,
    updatedRange: updateRes.updatedRange || rowRangeRaw,
    rowNumber: binding.rowNumber,
  };
}

/**
 * Safely appends a brand-new lead row to the selected tab (zero row deletions ever).
 */
export async function appendSheetLeadRow(params: {
  accessToken: string;
  spreadsheetId: string;
  tabTitle: string;
  schema: SheetColumnMap;
  lead: Omit<CrmLead, 'id'>;
  stageLabel: string;
}): Promise<{ updatedRange: string }> {
  const { accessToken, spreadsheetId, tabTitle, schema, lead, stageLabel } = params;
  const colCount = Math.max(schema.headers.length, 6);
  const rowValues = Array.from({ length: colCount }, () => '');

  const place = (colIdx: number, val: string) => {
    if (colIdx >= 0 && colIdx < rowValues.length) {
      rowValues[colIdx] = val;
    }
  };

  if (schema.companyCol >= 0) place(schema.companyCol, lead.company);
  else place(0, lead.company);

  if (schema.nameCol >= 0 && schema.nameCol !== schema.companyCol) {
    place(schema.nameCol, lead.name);
  } else if (schema.companyCol === 0) {
    place(1, lead.name);
  }

  if (schema.contactCol >= 0) place(schema.contactCol, lead.contact);
  if (schema.stageCol >= 0) place(schema.stageCol, stageLabel);
  if (schema.valueCol >= 0) place(schema.valueCol, String(lead.valueEstimate));
  if (schema.followUpCol >= 0 && lead.nextFollowUp) place(schema.followUpCol, lead.nextFollowUp);
  if (schema.notesCol >= 0 && lead.notes) place(schema.notesCol, lead.notes);
  if (schema.siteUrlCol >= 0 && lead.siteUrl) place(schema.siteUrlCol, lead.siteUrl);

  const appendRange = encodeURIComponent(`${escapeTabTitle(tabTitle)}!A1`);
  const res = await sheetsFetch<{ updates?: { updatedRange?: string } }>(
    `${SHEETS_API_BASE}/${spreadsheetId}/values/${appendRange}:append?valueInputOption=USER_ENTERED&insertDataOption=INSERT_ROWS`,
    accessToken,
    {
      method: 'POST',
      body: JSON.stringify({
        majorDimension: 'ROWS',
        values: [rowValues],
      }),
    }
  );

  return {
    updatedRange: res.updates?.updatedRange || `${tabTitle}!A1`,
  };
}
