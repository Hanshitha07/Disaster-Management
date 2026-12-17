import React, { useMemo, useState } from 'react';
import { Download, FileText, Printer, Sparkles, Loader2 } from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { generateSituationReportWithGemini } from '../services/gemini';
import {
  SUPPORTED_LANGUAGES,
  type MissingPersonReport,
  type RescueTeamProfile,
  type SafePlace,
  type SatelliteSummarySnapshot,
  type SosDocument,
} from '../types/astra';

export const RescueReports: React.FC<{
  team: RescueTeamProfile;
  sosList: SosDocument[];
  missingList: MissingPersonReport[];
  safePlaces: SafePlace[];
  satelliteSummary: SatelliteSummarySnapshot | null;
}> = ({ team, sosList, missingList, safePlaces, satelliteSummary }) => {
  const { language } = useAstra();
  const [fromDate, setFromDate] = useState(
    new Date(Date.now() - 1000 * 60 * 60 * 24 * 7).toISOString().slice(0, 10)
  );
  const [toDate, setToDate] = useState(new Date().toISOString().slice(0, 10));
  const [sitrepEn, setSitrepEn] = useState<string | null>(null);
  const [sitrepLocal, setSitrepLocal] = useState<string | null>(null);
  const [generating, setGenerating] = useState(false);

  const fromMs = Date.parse(`${fromDate}T00:00:00`) || 0;
  const toMs = Date.parse(`${toDate}T23:59:59`) || Date.now();

  const filteredSos = useMemo(
    () => sosList.filter((s) => s.createdAt >= fromMs && s.createdAt <= toMs),
    [sosList, fromMs, toMs]
  );

  const metrics = useMemo(() => {
    const byStatus: Record<string, number> = {};
    const byDisaster: Record<string, number> = {};
    const byNeed: Record<string, number> = {};
    let peopleRescued = 0;
    let foodPacketsSent = 0;
    const acceptTimes: number[] = [];
    const resolveTimes: number[] = [];

    for (const s of filteredSos) {
      byStatus[s.status] = (byStatus[s.status] || 0) + 1;
      byDisaster[s.disasterType] = (byDisaster[s.disasterType] || 0) + 1;
      for (const n of s.needs) {
        byNeed[n] = (byNeed[n] || 0) + 1;
      }
      if (s.checkboxes.resolved?.rescuedCount) {
        peopleRescued += s.checkboxes.resolved.rescuedCount;
      } else if (s.status === 'RESOLVED') {
        peopleRescued += s.peopleCounts.total;
      }
      if (s.checkboxes.foodSent?.quantity) {
        foodPacketsSent += s.checkboxes.foodSent.quantity;
      }
      if (s.checkboxes.accepted?.at) {
        acceptTimes.push((s.checkboxes.accepted.at - s.createdAt) / 60000);
      }
      if (s.checkboxes.resolved?.at) {
        resolveTimes.push((s.checkboxes.resolved.at - s.createdAt) / 60000);
      }
    }

    const avg = (arr: number[]) =>
      arr.length ? Number((arr.reduce((a, b) => a + b, 0) / arr.length).toFixed(1)) : null;

    const openCount = filteredSos.filter(
      (s) => s.status !== 'RESOLVED' && s.status !== 'CANCELLED'
    ).length;
    const closedCount = filteredSos.length - openCount;

    const totalSafeCap = safePlaces.reduce((acc, p) => acc + (p.capacity || 0), 0);
    const totalSafeOcc = safePlaces.reduce((acc, p) => acc + (p.occupancy || 0), 0);

    return {
      totalSos: filteredSos.length,
      openCount,
      closedCount,
      byStatus,
      byDisaster,
      byNeed,
      peopleRescued,
      foodPacketsSent,
      avgAcceptMin: avg(acceptTimes),
      avgResolveMin: avg(resolveTimes),
      missingTotal: missingList.length,
      missingFound: missingList.filter(
        (m) => m.status === 'FOUND_ALIVE' || m.status === 'FOUND_INJURED'
      ).length,
      safePlacesCount: safePlaces.length,
      totalSafeCap,
      totalSafeOcc,
    };
  }, [filteredSos, missingList, safePlaces]);

  const handleDownloadCsv = () => {
    const headers = [
      'id',
      'createdAt',
      'disasterType',
      'status',
      'peopleTotal',
      'needs',
      'address',
      'assignedTeam',
    ];
    const rows = filteredSos.map((s) => [
      s.id,
      new Date(s.createdAt).toISOString(),
      s.disasterType,
      s.status,
      s.peopleCounts.total,
      s.needs.join(';'),
      `"${(s.location.addressText || '').replace(/"/g, '""')}"`,
      `"${(s.assignedTeamName || '').replace(/"/g, '""')}"`,
    ]);
    const csv = [headers.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `astra-report-${team.area.name}-${fromDate}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleGenerateSitrep = async () => {
    setGenerating(true);
    try {
      const statsPayload = {
        teamName: team.teamName,
        coverageArea: team.area.name,
        dateRange: `${fromDate} to ${toDate}`,
        ...metrics,
        satelliteSummary: satelliteSummary || 'No satellite scan run in this session',
      };
      const en = await generateSituationReportWithGemini(statsPayload, 'English');
      setSitrepEn(en);

      if (language && language !== 'en') {
        const meta = SUPPORTED_LANGUAGES.find((l) => l.code === language);
        const loc = await generateSituationReportWithGemini(
          statsPayload,
          meta ? meta.englishName : language
        );
        setSitrepLocal(loc);
      }
    } finally {
      setGenerating(false);
    }
  };

  return (
    <div className="space-y-4 pb-10">
      <div className="no-print rounded-2xl border border-slate-200 bg-white p-4 flex flex-wrap items-end justify-between gap-3 shadow-xs">
        <div className="flex flex-wrap items-end gap-3">
          <div>
            <label className="block text-xs text-slate-600 mb-1">From</label>
            <input
              type="date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
            />
          </div>
          <div>
            <label className="block text-xs text-slate-600 mb-1">To</label>
            <input
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
            />
          </div>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            disabled={generating}
            onClick={() => void handleGenerateSitrep()}
            className="inline-flex items-center gap-1.5 rounded-xl bg-sky-600 px-3.5 py-2 text-xs font-extrabold text-white"
          >
            {generating ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
            <span>Gemini SitRep</span>
          </button>
          <button
            type="button"
            onClick={handleDownloadCsv}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-bold text-slate-700 hover:bg-slate-50"
          >
            <Download className="h-4 w-4" />
            <span>CSV</span>
          </button>
          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-300 bg-emerald-50 px-3 py-2 text-xs font-bold text-emerald-800 hover:bg-emerald-100"
          >
            <Printer className="h-4 w-4" />
            <span>Print / PDF</span>
          </button>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-5 space-y-4 shadow-xs">
        <div className="border-b border-slate-200 pb-3">
          <h2 className="text-xl font-black text-slate-900 flex items-center gap-2">
            <FileText className="h-5 w-5 text-sky-600" />
            <span>ASTRA Operations Report — {team.area.name}</span>
          </h2>
          <p className="text-xs text-slate-600">
            Team: {team.teamName} ({team.teamType}) • Period: {fromDate} to {toDate}
          </p>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-center">
          <div className="rounded-xl bg-slate-50 border border-slate-200 p-3">
            <div className="text-2xl font-black text-slate-900">{metrics.totalSos}</div>
            <div className="text-xs text-slate-600">Total SOS ({metrics.openCount} open)</div>
          </div>
          <div className="rounded-xl bg-emerald-50 border border-emerald-200 p-3">
            <div className="text-2xl font-black text-emerald-700">{metrics.peopleRescued}</div>
            <div className="text-xs text-emerald-800">People Rescued/Assisted</div>
          </div>
          <div className="rounded-xl bg-amber-50 border border-amber-200 p-3">
            <div className="text-2xl font-black text-amber-700">{metrics.foodPacketsSent}</div>
            <div className="text-xs text-amber-800">Food Packets Sent</div>
          </div>
          <div className="rounded-xl bg-sky-50 border border-sky-200 p-3">
            <div className="text-2xl font-black text-sky-700">
              {metrics.avgAcceptMin !== null ? `${metrics.avgAcceptMin}m` : '—'}
            </div>
            <div className="text-xs text-sky-800">Avg Accept Time</div>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
          <div className="rounded-xl bg-slate-50 border border-slate-200 p-3 text-slate-800">
            <div className="font-bold text-slate-700 mb-1">By Status</div>
            {Object.entries(metrics.byStatus).map(([k, v]) => (
              <div key={k} className="flex justify-between">
                <span>{k}</span>
                <strong>{v}</strong>
              </div>
            ))}
          </div>
          <div className="rounded-xl bg-slate-50 border border-slate-200 p-3 text-slate-800">
            <div className="font-bold text-slate-700 mb-1">Missing Persons & Shelters</div>
            <div>Missing Reports: {metrics.missingTotal} ({metrics.missingFound} found)</div>
            <div>Safe Places: {metrics.safePlacesCount}</div>
            <div>Shelter Occupancy: {metrics.totalSafeOcc} / {metrics.totalSafeCap}</div>
            <div>Avg Resolve Time: {metrics.avgResolveMin ?? '—'} min</div>
          </div>
          <div className="rounded-xl bg-slate-50 border border-slate-200 p-3 text-slate-800">
            <div className="font-bold text-slate-700 mb-1">Satellite Summary</div>
            {satelliteSummary ? (
              <div className="space-y-0.5">
                <div>Mode: {satelliteSummary.mode}</div>
                <div>Pre: {satelliteSummary.preSceneDate?.slice(0, 10) || '—'}</div>
                <div>Post: {satelliteSummary.postSceneDate?.slice(0, 10) || '—'}</div>
                <div>Flooded km²: {satelliteSummary.floodedAreaKm2 ?? 'Visual only'}</div>
              </div>
            ) : (
              <div className="text-slate-500">Run Satellite scan to include imagery metrics.</div>
            )}
          </div>
        </div>

        {sitrepEn && (
          <div className="rounded-xl border border-sky-300 bg-sky-50 p-4 space-y-2">
            <div className="text-xs font-black uppercase text-sky-800">
              AI Situation Report (English — Built strictly from Firestore data)
            </div>
            <div className="text-sm text-slate-800 whitespace-pre-line">{sitrepEn}</div>
          </div>
        )}

        {sitrepLocal && (
          <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 space-y-2">
            <div className="text-xs font-black uppercase text-amber-800">
              AI Situation Report (Selected Language)
            </div>
            <div className="text-sm text-slate-800 whitespace-pre-line">{sitrepLocal}</div>
          </div>
        )}
      </div>
    </div>
  );
};
