(() => {
  'use strict';

  /** @type {{rows: Array<any>} | null} */
  let ultimoResultado = null;

  const els = {
    csvFile: document.getElementById('csvFile'),
    csvText: document.getElementById('csvText'),
    btnEjemplo: document.getElementById('btnEjemplo'),
    btnCalcular: document.getElementById('btnCalcular'),
    btnDescargar: document.getElementById('btnDescargar'),
    statusBox: document.getElementById('statusBox'),
    fileInfo: document.getElementById('fileInfo'),
    resPeriodo: document.getElementById('resPeriodo'),
    resHoras: document.getElementById('resHoras'),
    resConsumo: document.getElementById('resConsumo'),
    resTotal: document.getElementById('resTotal'),
    resMedio: document.getElementById('resMedio'),
    tablaDias: document.getElementById('tablaDias'),
    tablaHoras: document.getElementById('tablaHoras'),
  };

  const EJEMPLO_CSV = [
    'fecha_hora,consumo_kwh',
    '2026-05-10T00:00:00+02:00,0.125',
    '2026-05-10T01:00:00+02:00,0.110',
    '2026-05-10T02:00:00+02:00,0.098',
    '2026-05-10T03:00:00+02:00,0.095',
    '2026-05-10T04:00:00+02:00,0.092',
    '2026-05-10T05:00:00+02:00,0.090',
    '2026-05-10T06:00:00+02:00,0.105',
    '2026-05-10T07:00:00+02:00,0.160',
    '2026-05-10T08:00:00+02:00,0.210',
    '2026-05-10T09:00:00+02:00,0.180',
    '2026-05-10T10:00:00+02:00,0.165',
    '2026-05-10T11:00:00+02:00,0.150',
    '2026-05-10T12:00:00+02:00,0.155',
    '2026-05-10T13:00:00+02:00,0.170',
    '2026-05-10T14:00:00+02:00,0.190',
    '2026-05-10T15:00:00+02:00,0.160',
    '2026-05-10T16:00:00+02:00,0.150',
    '2026-05-10T17:00:00+02:00,0.165',
    '2026-05-10T18:00:00+02:00,0.185',
    '2026-05-10T19:00:00+02:00,0.220',
    '2026-05-10T20:00:00+02:00,0.260',
    '2026-05-10T21:00:00+02:00,0.280',
    '2026-05-10T22:00:00+02:00,0.240',
    '2026-05-10T23:00:00+02:00,0.170',
    '2026-05-11T00:00:00+02:00,0.120',
    '2026-05-11T01:00:00+02:00,0.108',
  ].join('\n');

  function showStatus(message, type = 'info') {
    els.statusBox.textContent = message;
    els.statusBox.className = `status show ${type}`;
  }

  function clearStatus() {
    els.statusBox.textContent = '';
    els.statusBox.className = 'status';
  }

  function setLoading(loading) {
    els.btnCalcular.disabled = loading;
    els.btnEjemplo.disabled = loading;
    els.csvFile.disabled = loading;
  }

  function formatNumber(value, min = 2, max = 6) {
    return new Intl.NumberFormat('es-ES', {
      minimumFractionDigits: min,
      maximumFractionDigits: max,
    }).format(value);
  }

  function formatEur(value) {
    return new Intl.NumberFormat('es-ES', {
      style: 'currency',
      currency: 'EUR',
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(value);
  }

  function formatDateISO(iso) {
    const [y, m, d] = iso.split('-');
    return `${d}/${m}/${y}`;
  }

  function normalizeHeader(value) {
    return String(value || '')
      .trim()
      .toLowerCase()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/[^a-z0-9]+/g, '_')
      .replace(/^_+|_+$/g, '');
  }

  function detectDelimiter(text) {
    const firstLine = text.split(/\r?\n/).find((l) => l.trim().length > 0) || '';
    const candidates = [';', '\t', ','];
    let best = ';';
    let bestCount = -1;
    for (const c of candidates) {
      const count = firstLine.split(c).length;
      if (count > bestCount) {
        best = c;
        bestCount = count;
      }
    }
    return best;
  }

  function parseDelimited(text, delimiter) {
    const rows = [];
    let row = [];
    let field = '';
    let inQuotes = false;

    for (let i = 0; i < text.length; i++) {
      const ch = text[i];
      const next = text[i + 1];
      if (inQuotes) {
        if (ch === '"' && next === '"') {
          field += '"';
          i++;
        } else if (ch === '"') {
          inQuotes = false;
        } else {
          field += ch;
        }
      } else if (ch === '"') {
        inQuotes = true;
      } else if (ch === delimiter) {
        row.push(field);
        field = '';
      } else if (ch === '\n') {
        row.push(field);
        rows.push(row);
        row = [];
        field = '';
      } else if (ch === '\r') {
        // ignore; handle on \n
      } else {
        field += ch;
      }
    }
    if (field.length > 0 || row.length > 0) {
      row.push(field);
      rows.push(row);
    }
    return rows;
  }

  function parseNumber(raw, context) {
    const original = String(raw ?? '').trim();
    if (!original) throw new Error(`Valor numérico vacío en ${context}.`);
    let s = original.replace(/\s+/g, '').replace(/€/g, '');
    // If it has both separators, assume the last one is decimal.
    const lastComma = s.lastIndexOf(',');
    const lastDot = s.lastIndexOf('.');
    if (lastComma !== -1 && lastDot !== -1) {
      if (lastComma > lastDot) {
        s = s.replace(/\./g, '').replace(',', '.');
      } else {
        s = s.replace(/,/g, '');
      }
    } else if (lastComma !== -1) {
      s = s.replace(',', '.');
    }
    const n = Number(s);
    if (!Number.isFinite(n)) {
      throw new Error(`No se pudo interpretar el número "${original}" en ${context}.`);
    }
    return n;
  }

  function pad2(n) {
    return String(n).padStart(2, '0');
  }

  function parseDateToISO(raw, context) {
    const s = String(raw ?? '').trim();
    if (!s) throw new Error(`Fecha vacía en ${context}.`);

    // YYYY-MM-DD or YYYY/MM/DD (optionally with time)
    let m = s.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[ T].*)?$/);
    if (m) {
      const y = Number(m[1]);
      const mo = Number(m[2]);
      const d = Number(m[3]);
      return toISODate(y, mo, d, context, s);
    }

    // DD/MM/YYYY or DD-MM-YYYY
    m = s.match(/^(\d{1,2})[-/](\d{1,2})[-/](\d{4})(?:[ T].*)?$/);
    if (m) {
      const d = Number(m[1]);
      const mo = Number(m[2]);
      const y = Number(m[3]);
      return toISODate(y, mo, d, context, s);
    }

    throw new Error(`Fecha no reconocida "${s}" en ${context}. Usa YYYY-MM-DD o DD/MM/YYYY.`);
  }

  function toISODate(year, month, day, context, original) {
    const dt = new Date(Date.UTC(year, month - 1, day));
    if (
      dt.getUTCFullYear() !== year ||
      dt.getUTCMonth() !== month - 1 ||
      dt.getUTCDate() !== day
    ) {
      throw new Error(`Fecha inválida "${original}" en ${context}.`);
    }
    return `${year}-${pad2(month)}-${pad2(day)}`;
  }

  function parseHour(raw, context) {
    const s = String(raw ?? '').trim();
    if (!s) throw new Error(`Hora vacía en ${context}.`);

    // Range like 00-01, 00:00-01:00, 0-1
    let m = s.match(/^(\d{1,2})(?::(\d{2}))?(?::\d{2})?\s*-\s*(\d{1,2})(?::(\d{2}))?(?::\d{2})?$/);
    if (m) {
      const start = Number(m[1]);
      if (start < 0 || start > 23) throw new Error(`Hora fuera de rango (0-23) en ${context}: "${s}".`);
      return start;
    }

    // Simple hour: 0, 00, 00:00, 00:00:00, 23
    m = s.match(/^(\d{1,2})(?::(\d{2}))?(?::(\d{2}))?$/);
    if (m) {
      const hour = Number(m[1]);
      const minute = m[2] != null ? Number(m[2]) : 0;
      if (hour === 24 && minute === 0) return 0; // tolerate 24:00 as 00
      if (hour < 0 || hour > 23) throw new Error(`Hora fuera de rango (0-23) en ${context}: "${s}".`);
      if (minute < 0 || minute > 59) throw new Error(`Minutos inválidos en ${context}: "${s}".`);
      // Keep hour start; consumption is hourly in this use case.
      return hour;
    }

    throw new Error(`Hora no reconocida "${s}" en ${context}. Usa 0-23, 00:00 o 00-01.`);
  }

  function extractDateTimeParts(raw, context) {
    const s = String(raw ?? '').trim();
    if (!s) throw new Error(`Fecha/hora vacía en ${context}.`);

    // ISO-like: 2026-05-01 00:00, 2026-05-01T00:00:00, 2026-05-01T00:00:00+01:00, ...Z
    let m = s.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})[ T](\d{1,2})(?::(\d{2}))?(?::(\d{2}))?(?:\.\d+)?(?:Z|[+-]\d{2}:?\d{2})?$/i);
    if (m) {
      return {
        date: toISODate(Number(m[1]), Number(m[2]), Number(m[3]), context, s),
        hour: parseHour(`${m[4]}:${m[5] || '00'}`, context),
      };
    }
    // ES-like: 01/05/2026 00:00 (optional timezone)
    m = s.match(/^(\d{1,2})[-/](\d{1,2})[-/](\d{4})[ T](\d{1,2})(?::(\d{2}))?(?::(\d{2}))?(?:\.\d+)?(?:Z|[+-]\d{2}:?\d{2})?$/i);
    if (m) {
      return {
        date: toISODate(Number(m[3]), Number(m[2]), Number(m[1]), context, s),
        hour: parseHour(`${m[4]}:${m[5] || '00'}`, context),
      };
    }
    return null;
  }

  function findColumnIndex(headers, candidates) {
    for (const c of candidates) {
      const idx = headers.indexOf(c);
      if (idx !== -1) return idx;
    }
    return -1;
  }

  function parseConsumptionCsv(text) {
    const cleaned = text.replace(/^\uFEFF/, '');
    const lines = cleaned.split(/\r?\n/).filter((l) => l.trim().length > 0);
    if (lines.length === 0) throw new Error('El CSV está vacío.');

    const delimiter = detectDelimiter(cleaned);
    const rows = parseDelimited(cleaned, delimiter)
      .map((r) => r.map((c) => String(c ?? '').trim()))
      .filter((r) => r.some((c) => c.length > 0));

    if (rows.length === 0) throw new Error('El CSV no contiene filas de datos.');

    const first = rows[0].map(normalizeHeader);
    const hasHeader = first.some((h) => [
      'fecha', 'date', 'dia', 'hora', 'hour', 'consumo', 'consumo_kwh', 'kwh', 'energia', 'datetime', 'fecha_hora', 'fechahora'
    ].includes(h));

    let headers = [];
    let dataRows = rows;
    if (hasHeader) {
      headers = first;
      dataRows = rows.slice(1);
    } else {
      // No header: guess by column count
      const n = rows[0].length;
      if (n >= 3) headers = ['fecha', 'hora', 'consumo_kwh'];
      else if (n === 2) headers = ['fecha_hora', 'consumo_kwh'];
      else throw new Error('No se pudo detectar el formato del CSV. Usa columnas: fecha, hora, consumo_kwh.');
    }

    const idxDate = findColumnIndex(headers, ['fecha', 'date', 'dia', 'dia_fecha']);
    const idxHour = findColumnIndex(headers, ['hora', 'hour', 'hora_inicio', 'intervalo', 'periodo']);
    const idxKwh = findColumnIndex(headers, ['consumo_kwh', 'kwh', 'consumo', 'energia_kwh', 'energia', 'consumokwh', 'valor']);
    const idxDateTime = findColumnIndex(headers, ['fecha_hora', 'fechahora', 'datetime', 'timestamp', 'fecha_y_hora', 'date_time']);

    const consumos = [];
    for (let i = 0; i < dataRows.length; i++) {
      const row = dataRows[i];
      if (row.every((c) => !String(c).trim())) continue;
      const lineNum = hasHeader ? i + 2 : i + 1;
      const context = `línea ${lineNum}`;

      let dateISO;
      let hour;
      if (idxDate !== -1 && idxHour !== -1) {
        dateISO = parseDateToISO(row[idxDate], context);
        hour = parseHour(row[idxHour], context);
      } else if (idxDateTime !== -1) {
        const parts = extractDateTimeParts(row[idxDateTime], context);
        if (!parts) throw new Error(`No se pudo leer fecha y hora en ${context}: "${row[idxDateTime]}".`);
        dateISO = parts.date;
        hour = parts.hour;
      } else if (idxDate !== -1 && idxHour === -1) {
        // Maybe date column contains datetime
        const parts = extractDateTimeParts(row[idxDate], context);
        if (parts) {
          dateISO = parts.date;
          hour = parts.hour;
        } else {
          throw new Error(`Falta la columna de hora en ${context}. Cabeceras detectadas: ${headers.join(', ')}`);
        }
      } else if (!hasHeader && row.length >= 3) {
        dateISO = parseDateToISO(row[0], context);
        hour = parseHour(row[1], context);
      } else if (!hasHeader && row.length === 2) {
        const parts = extractDateTimeParts(row[0], context);
        if (!parts) throw new Error(`No se pudo interpretar fecha/hora en ${context}: "${row[0]}".`);
        dateISO = parts.date;
        hour = parts.hour;
      } else {
        throw new Error(
          `No se reconocieron las columnas del CSV. Se esperan cabeceras como fecha;hora;consumo_kwh. ` +
          `Cabeceras detectadas: ${headers.length ? headers.join(', ') : '(sin cabecera)'}.`
        );
      }

      let kwhRaw;
      if (idxKwh !== -1) {
        kwhRaw = row[idxKwh];
      } else if (!hasHeader && row.length >= 3) {
        kwhRaw = row[2];
      } else if (!hasHeader && row.length === 2) {
        kwhRaw = row[1];
      } else {
        // Fallback: last column
        kwhRaw = row[row.length - 1];
      }

      const kwh = parseNumber(kwhRaw, `${context} (consumo)`);
      if (kwh < 0) throw new Error(`El consumo no puede ser negativo en ${context}: ${kwhRaw}.`);
      if (kwh > 100000) {
        throw new Error(`Consumo sospechosamente alto en ${context}: ${kwhRaw} kWh. Revisa el separador decimal.`);
      }

      consumos.push({ date: dateISO, hour, kwh, lineNum });
    }

    if (consumos.length === 0) {
      throw new Error('No se encontraron filas de consumo válidas en el CSV.');
    }

    // Validate duplicates
    const seen = new Set();
    for (const c of consumos) {
      const key = `${c.date}|${c.hour}`;
      if (seen.has(key)) {
        throw new Error(`Consumo duplicado para ${formatDateISO(c.date)} hora ${pad2(c.hour)}:00. Revisa el CSV.`);
      }
      seen.add(key);
    }

    consumos.sort((a, b) => (a.date === b.date ? a.hour - b.hour : a.date.localeCompare(b.date)));
    return { consumos, delimiter, hasHeader, headers };
  }

  async function fetchPricesForDate(dateISO) {
    const url = `/api/precios?date=${encodeURIComponent(dateISO)}`;
    let response;
    try {
      response = await fetch(url, { headers: { 'Accept': 'application/json' } });
    } catch (err) {
      throw new Error(`No se pudo conectar con el servidor local para obtener precios de ${formatDateISO(dateISO)}. ¿Está arrancado "node server.js"? (${err.message})`);
    }

    const text = await response.text();
    let data;
    try {
      data = JSON.parse(text);
    } catch {
      throw new Error(`Respuesta no válida del servidor local para ${formatDateISO(dateISO)}: ${text.slice(0, 200)}`);
    }

    if (!response.ok) {
      const msg = data && data.error ? data.error : `Error HTTP ${response.status}`;
      const detalle = data && data.detalle ? ` Detalle: ${typeof data.detalle === 'string' ? data.detalle : JSON.stringify(data.detalle).slice(0, 200)}` : '';
      throw new Error(`${msg} (fecha ${formatDateISO(dateISO)}).${detalle}`);
    }
    return data;
  }

  function parseEsiosHour(rawHora, context) {
    const s = String(rawHora ?? '').trim();
    // Common ESIOS format: "00-01"
    const m = s.match(/^(\d{1,2})\s*-\s*(\d{1,2})$/);
    if (m) {
      const start = Number(m[1]);
      if (start >= 0 && start <= 23) return start;
    }
    // Fallback: try generic parser
    return parseHour(s, context);
  }

  function parseEsiosPriceValue(raw, context) {
    if (raw == null || raw === '') throw new Error(`Precio vacío en ${context}.`);
    if (typeof raw === 'number') return raw;
    return parseNumber(raw, context);
  }

  function parseEsiosDayPrices(esiosJson, dateISO) {
    if (!esiosJson || !Array.isArray(esiosJson.PVPC)) {
      throw new Error(`La respuesta de ESIOS para ${formatDateISO(dateISO)} no contiene el array PVPC.`);
    }
    const entries = esiosJson.PVPC;
    if (entries.length === 0) {
      throw new Error(`ESIOS no devolvió precios PVPC para ${formatDateISO(dateISO)}.`);
    }

    const byHour = new Map();
    for (let i = 0; i < entries.length; i++) {
      const e = entries[i];
      const context = `ESIOS ${formatDateISO(dateISO)} fila ${i + 1}`;
      const hour = parseEsiosHour(e.Hora, context);

      // ESIOS gives PCB in EUR/MWh (and sometimes other fields). Old app used PCB/1000.
      const rawPcb = e.PCB ?? e['PCB'];
      if (rawPcb == null) {
        throw new Error(`No se encontró el campo PCB en la respuesta de ESIOS para ${formatDateISO(dateISO)}.`);
      }
      const eurMwh = parseEsiosPriceValue(rawPcb, `${context} (PCB)`);
      const eurKwh = eurMwh / 1000;

      if (!byHour.has(hour)) byHour.set(hour, []);
      byHour.get(hour).push({
        hour,
        eurKwh,
        eurMwh,
        rawHora: String(e.Hora ?? ''),
        dia: String(e.Dia ?? ''),
      });
    }

    return byHour;
  }

  async function calcular() {
    const csv = els.csvText.value;
    if (!csv.trim()) {
      throw new Error('Pega o carga un CSV con el consumo por horas.');
    }

    clearStatus();
    showStatus('Leyendo CSV...', 'info');

    const { consumos } = parseConsumptionCsv(csv);
    const fechas = Array.from(new Set(consumos.map((c) => c.date))).sort();

    showStatus(`CSV leído: ${consumos.length} filas (${fechas.length} día/s). Consultando precios en ESIOS...`, 'info');

    // Fetch prices per date (parallel, but limited to avoid hammering)
    const priceMapByDate = new Map();
    const concurrency = 4;
    let completed = 0;
    const queue = fechas.slice();

    async function worker() {
      while (queue.length > 0) {
        const date = queue.shift();
        const json = await fetchPricesForDate(date);
        priceMapByDate.set(date, parseEsiosDayPrices(json, date));
        completed++;
        showStatus(`Consultando precios en ESIOS... ${completed}/${fechas.length} día(s)`, 'info');
      }
    }

    const workers = Array.from({ length: Math.min(concurrency, queue.length) }, () => worker());
    await Promise.all(workers);

    // Calculate per row
    const detalleHoras = [];
    const warnings = [];
    let totalKwh = 0;
    let totalEur = 0;

    for (const c of consumos) {
      const pricesByHour = priceMapByDate.get(c.date);
      if (!pricesByHour) {
        throw new Error(`No se encontraron precios cargados para ${formatDateISO(c.date)}.`);
      }
      const priceEntries = pricesByHour.get(c.hour);
      if (!priceEntries || priceEntries.length === 0) {
        throw new Error(
          `No hay precio PVPC en ESIOS para ${formatDateISO(c.date)} hora ${pad2(c.hour)}:00. ` +
          `Comprueba que la hora del CSV coincide con la del día (cambios de hora: 23/25 horas).`
        );
      }
      if (priceEntries.length > 1) {
        // DST repeated hour (autumn) can appear twice in ESIOS. If CSV gives one row for that hour,
        // we cannot know which of the two hourly prices applies. Use average and warn.
        const avg = priceEntries.reduce((s, p) => s + p.eurKwh, 0) / priceEntries.length;
        warnings.push(`${formatDateISO(c.date)} hora ${pad2(c.hour)}: ESIOS tiene ${priceEntries.length} precios (hora repetida por cambio de hora). Se usa la media de esos precios (${formatNumber(avg, 6, 6)} €/kWh) porque el CSV solo trae una fila.`);
        const coste = c.kwh * avg;
        totalKwh += c.kwh;
        totalEur += coste;
        detalleHoras.push({
          date: c.date,
          hour: c.hour,
          rawHora: priceEntries.map((p) => p.rawHora).join('/'),
          kwh: c.kwh,
          precioEurKwh: avg,
          costeEur: coste,
          repetida: true,
        });
        continue;
      }

      const p = priceEntries[0];
      const coste = c.kwh * p.eurKwh;
      totalKwh += c.kwh;
      totalEur += coste;
      detalleHoras.push({
        date: c.date,
        hour: c.hour,
        rawHora: p.rawHora,
        kwh: c.kwh,
        precioEurKwh: p.eurKwh,
        costeEur: coste,
        repetida: false,
      });
    }

    // Per-day summary
    const byDay = new Map();
    for (const r of detalleHoras) {
      if (!byDay.has(r.date)) byDay.set(r.date, { date: r.date, horas: 0, kwh: 0, eur: 0 });
      const d = byDay.get(r.date);
      d.horas += 1;
      d.kwh += r.kwh;
      d.eur += r.costeEur;
    }
    const resumenDias = Array.from(byDay.values()).sort((a, b) => a.date.localeCompare(b.date));

    return {
      consumosCount: consumos.length,
      fechas,
      detalleHoras,
      resumenDias,
      totalKwh,
      totalEur,
      precioMedio: totalKwh > 0 ? totalEur / totalKwh : 0,
      warnings,
    };
  }

  function renderResultado(r) {
    ultimoResultado = r;
    els.resPeriodo.textContent = r.fechas.length === 1
      ? formatDateISO(r.fechas[0])
      : `${formatDateISO(r.fechas[0])} — ${formatDateISO(r.fechas[r.fechas.length - 1])} (${r.fechas.length} días)`;
    els.resHoras.textContent = String(r.consumosCount);
    els.resConsumo.textContent = `${formatNumber(r.totalKwh, 3, 6)} kWh`;
    els.resTotal.textContent = formatEur(r.totalEur);
    els.resMedio.textContent = r.totalKwh > 0 ? `${formatNumber(r.precioMedio, 6, 6)} €/kWh` : '-';

    // Daily table
    els.tablaDias.innerHTML = '';
    for (const d of r.resumenDias) {
      const tr = document.createElement('tr');
      const medio = d.kwh > 0 ? d.eur / d.kwh : 0;
      tr.innerHTML = `
        <td>${formatDateISO(d.date)}</td>
        <td>${d.horas}</td>
        <td>${formatNumber(d.kwh, 3, 6)}</td>
        <td>${formatEur(d.eur)}</td>
        <td>${d.kwh > 0 ? formatNumber(medio, 6, 6) : '-'}</td>
      `;
      els.tablaDias.appendChild(tr);
    }

    // Hourly table
    els.tablaHoras.innerHTML = '';
    const frag = document.createDocumentFragment();
    for (const h of r.detalleHoras) {
      const tr = document.createElement('tr');
      const horaLabel = h.rawHora && h.rawHora.includes('-') ? h.rawHora : `${pad2(h.hour)}:00-${pad2((h.hour + 1) % 24)}:00`;
      tr.innerHTML = `
        <td>${formatDateISO(h.date)}</td>
        <td>${horaLabel}</td>
        <td>${formatNumber(h.kwh, 3, 6)}</td>
        <td>${formatNumber(h.precioEurKwh, 6, 6)}</td>
        <td>${formatEur(h.costeEur)}</td>
      `;
      frag.appendChild(tr);
    }
    els.tablaHoras.appendChild(frag);

    // Mantener el detalle por hora plegado para que no ocupe tanto espacio.
    const detalleBox = document.getElementById('detalleHorasBox');
    if (detalleBox) detalleBox.open = false;

    els.btnDescargar.disabled = false;

    const baseMsg = `Cálculo completado: ${r.consumosCount} horas, ${formatNumber(r.totalKwh, 3, 3)} kWh, total PVPC ${formatEur(r.totalEur)}.`;
    if (r.warnings.length > 0) {
      showStatus(baseMsg + ' Avisos: ' + r.warnings.join(' | '), 'warn');
    } else {
      showStatus(baseMsg, 'ok');
    }
  }

  function resetResultado() {
    ultimoResultado = null;
    els.resPeriodo.textContent = '-';
    els.resHoras.textContent = '-';
    els.resConsumo.textContent = '-';
    els.resTotal.textContent = '-';
    els.resMedio.textContent = '-';
    els.tablaDias.innerHTML = '<tr><td colspan="5" class="empty">Sin datos todavía.</td></tr>';
    els.tablaHoras.innerHTML = '<tr><td colspan="5" class="empty">Sin datos todavía.</td></tr>';
    els.btnDescargar.disabled = true;
    const detalleBox = document.getElementById('detalleHorasBox');
    if (detalleBox) detalleBox.open = false;
  }

  function downloadCsv() {
    if (!ultimoResultado) return;
    const r = ultimoResultado;
    const lines = [
      'fecha;hora;consumo_kwh;precio_pvpc_eur_kwh;coste_eur'
    ];
    for (const h of r.detalleHoras) {
      lines.push([
        h.date,
        `${pad2(h.hour)}:00`,
        String(h.kwh).replace('.', ','),
        String(h.precioEurKwh).replace('.', ','),
        h.costeEur.toFixed(6).replace('.', ','),
      ].join(';'));
    }
    lines.push('');
    lines.push(`TOTAL_PERIODO;;;;${r.totalEur.toFixed(6).replace('.', ',')}`);
    lines.push(`CONSUMO_TOTAL_KWH;;;${String(r.totalKwh).replace('.', ',')};`);

    const blob = new Blob(["\uFEFF" + lines.join('\n')], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'detalle_pvpc_por_horas.csv';
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  }

  // Events
  els.btnEjemplo.addEventListener('click', () => {
    els.csvText.value = EJEMPLO_CSV;
    els.fileInfo.textContent = 'Ejemplo cargado (2 días, solo algunas horas del segundo día para demostrar el formato).';
    clearStatus();
    resetResultado();
  });

  els.csvFile.addEventListener('change', async (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    try {
      const text = await file.text();
      els.csvText.value = text;
      els.fileInfo.textContent = `Archivo cargado: ${file.name} (${formatNumber(file.size, 0, 0)} bytes)`;
      clearStatus();
      resetResultado();
    } catch (err) {
      showStatus(`No se pudo leer el archivo: ${err.message}`, 'error');
    } finally {
      // Permite volver a seleccionar el mismo archivo si hace falta.
      els.csvFile.value = '';
    }
  });

  els.btnCalcular.addEventListener('click', async () => {
    resetResultado();
    setLoading(true);
    try {
      const resultado = await calcular();
      renderResultado(resultado);
    } catch (err) {
      console.error(err);
      showStatus(err.message || String(err), 'error');
    } finally {
      setLoading(false);
    }
  });

  els.btnDescargar.addEventListener('click', downloadCsv);

  // Initial sample hint
  els.fileInfo.textContent = 'Ningún archivo cargado. Puedes pegar el CSV o usar el ejemplo.';
})();
