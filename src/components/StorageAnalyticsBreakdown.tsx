import React, { useState, useMemo } from 'react';
import { useVault } from '../context/VaultContext';
import { formatFileSize, FileCategory } from '../types/vault';
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  Tooltip,
  CartesianGrid,
  Legend,
} from 'recharts';
import {
  PieChart as PieChartIcon,
  BarChart3,
  HardDrive,
  Cloud,
  FileText,
  Image as ImageIcon,
  Music,
  FileSpreadsheet,
  Layers,
  Sparkles,
} from 'lucide-react';

interface CategoryStats {
  name: string;
  category: string;
  bytes: number;
  cloudBytes: number;
  localBytes: number;
  count: number;
  color: string;
}

const CATEGORY_COLORS: Record<string, string> = {
  'Documents & PDFs': '#06B6D4', // Cyan
  'Photos & Images': '#3B82F6', // Blue
  'Videos': '#8B5CF6', // Violet
  'Audio & Voice': '#F59E0B', // Amber
  'Spreadsheets': '#10B981', // Emerald
  'Other / Archives': '#EC4899', // Pink
};

export const StorageAnalyticsBreakdown: React.FC = () => {
  const { files, storageUsageReport } = useVault();
  const [metricMode, setMetricMode] = useState<'bytes' | 'count'>('bytes');
  const [activeChart, setActiveChart] = useState<'donut' | 'bar'>('donut');

  // Compute breakdown data
  const { categoryData, kpis } = useMemo(() => {
    let docBytes = 0, docCloud = 0, docCount = 0;
    let photoBytes = 0, photoCloud = 0, photoCount = 0;
    let videoBytes = 0, videoCloud = 0, videoCount = 0;
    let audioBytes = 0, audioCloud = 0, audioCount = 0;
    let sheetBytes = 0, sheetCloud = 0, sheetCount = 0;
    let otherBytes = 0, otherCloud = 0, otherCount = 0;

    files.forEach((f) => {
      const isCloud = f.syncStatus === 'SYNCED';
      const b = f.sizeBytes;

      switch (f.category) {
        case 'PDF':
        case 'DOCUMENT':
          docBytes += b;
          if (isCloud) docCloud += b;
          docCount++;
          break;
        case 'PHOTO':
          photoBytes += b;
          if (isCloud) photoCloud += b;
          photoCount++;
          break;
        case 'VIDEO':
          videoBytes += b;
          if (isCloud) videoCloud += b;
          videoCount++;
          break;
        case 'AUDIO':
          audioBytes += b;
          if (isCloud) audioCloud += b;
          audioCount++;
          break;
        case 'EXCEL':
          sheetBytes += b;
          if (isCloud) sheetCloud += b;
          sheetCount++;
          break;
        default:
          otherBytes += b;
          if (isCloud) otherCloud += b;
          otherCount++;
          break;
      }
    });

    const categories: CategoryStats[] = [
      {
        name: 'Documents & PDFs',
        category: 'DOCUMENT',
        bytes: docBytes,
        cloudBytes: docCloud,
        localBytes: Math.max(0, docBytes - docCloud),
        count: docCount,
        color: CATEGORY_COLORS['Documents & PDFs'],
      },
      {
        name: 'Photos & Images',
        category: 'PHOTO',
        bytes: photoBytes,
        cloudBytes: photoCloud,
        localBytes: Math.max(0, photoBytes - photoCloud),
        count: photoCount,
        color: CATEGORY_COLORS['Photos & Images'],
      },
      {
        name: 'Videos',
        category: 'VIDEO',
        bytes: videoBytes,
        cloudBytes: videoCloud,
        localBytes: Math.max(0, videoBytes - videoCloud),
        count: videoCount,
        color: CATEGORY_COLORS['Videos'],
      },
      {
        name: 'Audio & Voice',
        category: 'AUDIO',
        bytes: audioBytes,
        cloudBytes: audioCloud,
        localBytes: Math.max(0, audioBytes - audioCloud),
        count: audioCount,
        color: CATEGORY_COLORS['Audio & Voice'],
      },
      {
        name: 'Spreadsheets',
        category: 'EXCEL',
        bytes: sheetBytes,
        cloudBytes: sheetCloud,
        localBytes: Math.max(0, sheetBytes - sheetCloud),
        count: sheetCount,
        color: CATEGORY_COLORS['Spreadsheets'],
      },
    ].filter((c) => c.bytes > 0 || c.count > 0);

    // If other exists, append
    if (otherBytes > 0 || otherCount > 0) {
      categories.push({
        name: 'Other / Archives',
        category: 'OTHER',
        bytes: otherBytes,
        cloudBytes: otherCloud,
        localBytes: Math.max(0, otherBytes - otherCloud),
        count: otherCount,
        color: CATEGORY_COLORS['Other / Archives'],
      });
    }

    const totalBytes = files.reduce((acc, f) => acc + f.sizeBytes, 0);
    const totalCloudBytes = files
      .filter((f) => f.syncStatus === 'SYNCED')
      .reduce((acc, f) => acc + f.sizeBytes, 0);

    return {
      categoryData: categories,
      kpis: {
        totalFiles: files.length,
        totalBytes,
        totalCloudBytes,
        docBytes,
        mediaBytes: photoBytes + videoBytes,
        audioBytes,
      },
    };
  }, [files]);

  // Formatted data for BarChart (converted to MB for readable axis)
  const barChartData = useMemo(() => {
    return categoryData.map((c) => ({
      name: c.name.split(' ')[0], // short name for x-axis
      fullName: c.name,
      'Cloud Synced (MB)': parseFloat((c.cloudBytes / (1024 * 1024)).toFixed(2)),
      'Local Device (MB)': parseFloat((c.localBytes / (1024 * 1024)).toFixed(2)),
      filesCount: c.count,
    }));
  }, [categoryData]);

  // Formatted data for Donut PieChart
  const pieChartData = useMemo(() => {
    return categoryData.map((c) => ({
      name: c.name,
      value: metricMode === 'bytes' ? Math.round(c.bytes / 1024) : c.count, // KB or count
      bytesFormatted: formatFileSize(c.bytes),
      count: c.count,
      color: c.color,
    }));
  }, [categoryData, metricMode]);

  const CustomPieTooltip = ({ active, payload }: any) => {
    if (active && payload && payload.length) {
      const data = payload[0].payload;
      return (
        <div className="bg-slate-900/95 border border-slate-800 rounded-xl p-3 shadow-2xl text-xs space-y-1">
          <p className="font-semibold text-white">{data.name}</p>
          <div className="flex items-center gap-2 font-mono tabular-nums text-slate-300">
            <span>Size: {data.bytesFormatted}</span>
            <span aria-hidden="true">·</span>
            <span>{data.count} file(s)</span>
          </div>
          {kpis.totalBytes > 0 && (
            <p className="text-[11px] text-cyan-400 font-mono">
              {((payload[0].value / (metricMode === 'bytes' ? Math.round(kpis.totalBytes / 1024) : kpis.totalFiles)) * 100).toFixed(1)}% of total
            </p>
          )}
        </div>
      );
    }
    return null;
  };

  const CustomBarTooltip = ({ active, payload, label }: any) => {
    if (active && payload && payload.length) {
      const full = payload[0]?.payload?.fullName || label;
      return (
        <div className="bg-slate-900/95 border border-slate-800 rounded-xl p-3 shadow-2xl text-xs space-y-1.5">
          <p className="font-semibold text-white">{full}</p>
          {payload.map((item: any, i: number) => (
            <div key={i} className="flex items-center justify-between gap-4 font-mono tabular-nums">
              <span className="flex items-center gap-1.5" style={{ color: item.color }}>
                <span className="w-2 h-2 rounded-full" style={{ backgroundColor: item.color }} />
                <span>{item.name}</span>
              </span>
              <span className="text-white font-medium">{item.value} MB</span>
            </div>
          ))}
          <p className="text-[11px] text-slate-400 pt-1 border-t border-slate-800 font-mono">
            Total files: {payload[0]?.payload?.filesCount}
          </p>
        </div>
      );
    }
    return null;
  };

  return (
    <div className="p-6 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl space-y-6">
      {/* Header & Controls */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div>
          <h3 className="text-sm font-bold text-white flex items-center gap-2">
            <PieChartIcon className="w-4 h-4 text-cyan-400" />
            <span>Storage Utilization & Analytics</span>
          </h3>
          <p className="text-xs text-slate-400 mt-0.5">
            Breakdown across document types, media archives, and cloud sync status
          </p>
        </div>

        <div className="flex items-center gap-2">
          {/* Chart Type Toggle */}
          <div className="flex items-center bg-slate-950 border border-slate-800 rounded-lg p-0.5 text-xs">
            <button
              onClick={() => setActiveChart('donut')}
              className={`p-1.5 rounded-md transition-colors ${
                activeChart === 'donut' ? 'bg-slate-800 text-cyan-400 font-medium' : 'text-slate-400 hover:text-slate-200'
              }`}
              title="Donut Distribution"
            >
              <PieChartIcon className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={() => setActiveChart('bar')}
              className={`p-1.5 rounded-md transition-colors ${
                activeChart === 'bar' ? 'bg-slate-800 text-cyan-400 font-medium' : 'text-slate-400 hover:text-slate-200'
              }`}
              title="Cloud vs Local Comparison"
            >
              <BarChart3 className="w-3.5 h-3.5" />
            </button>
          </div>

          {/* Metric Mode Toggle */}
          <div className="flex items-center bg-slate-950 border border-slate-800 rounded-lg p-0.5 text-xs">
            <button
              onClick={() => setMetricMode('bytes')}
              className={`px-2.5 py-1 rounded-md transition-colors ${
                metricMode === 'bytes' ? 'bg-cyan-500/10 text-cyan-300 font-medium' : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              By Size
            </button>
            <button
              onClick={() => setMetricMode('count')}
              className={`px-2.5 py-1 rounded-md transition-colors ${
                metricMode === 'count' ? 'bg-cyan-500/10 text-cyan-300 font-medium' : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              By Count
            </button>
          </div>
        </div>
      </div>

      {/* KPI Metric Strip */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800/80">
          <div className="flex items-center gap-1.5 text-cyan-400 text-xs font-medium mb-1">
            <Cloud className="w-3.5 h-3.5" />
            <span>Telegram Cloud</span>
          </div>
          <p className="text-base font-bold text-white font-mono tabular-nums">
            {formatFileSize(kpis.totalCloudBytes)}
          </p>
          <p className="text-[11px] text-slate-500 mt-0.5">
            {files.filter((f) => f.syncStatus === 'SYNCED').length} files synced
          </p>
        </div>

        <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800/80">
          <div className="flex items-center gap-1.5 text-indigo-400 text-xs font-medium mb-1">
            <FileText className="w-3.5 h-3.5" />
            <span>Docs & PDFs</span>
          </div>
          <p className="text-base font-bold text-white font-mono tabular-nums">
            {formatFileSize(kpis.docBytes)}
          </p>
          <p className="text-[11px] text-slate-500 mt-0.5">Scans & contracts</p>
        </div>

        <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800/80">
          <div className="flex items-center gap-1.5 text-blue-400 text-xs font-medium mb-1">
            <ImageIcon className="w-3.5 h-3.5" />
            <span>Media Storage</span>
          </div>
          <p className="text-base font-bold text-white font-mono tabular-nums">
            {formatFileSize(kpis.mediaBytes)}
          </p>
          <p className="text-[11px] text-slate-500 mt-0.5">Photos & video clips</p>
        </div>

        <div className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800/80">
          <div className="flex items-center gap-1.5 text-emerald-400 text-xs font-medium mb-1">
            <HardDrive className="w-3.5 h-3.5" />
            <span>Freable Cache</span>
          </div>
          <p className="text-base font-bold text-white font-mono tabular-nums">
            {formatFileSize(storageUsageReport.syncedLocalBytes)}
          </p>
          <p className="text-[11px] text-slate-500 mt-0.5">Preserved in Cloud</p>
        </div>
      </div>

      {/* Main Charts Area */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
        {/* Left: Recharts Viewport */}
        <div className="lg:col-span-7 h-64 sm:h-72 w-full flex items-center justify-center">
          {activeChart === 'donut' ? (
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={pieChartData}
                  cx="50%"
                  cy="50%"
                  innerRadius={55}
                  outerRadius={85}
                  paddingAngle={3}
                  dataKey="value"
                  animationDuration={800}
                >
                  {pieChartData.map((entry, index) => (
                    <Cell key={`cell-${index}`} fill={entry.color} stroke="#0F172A" strokeWidth={2} />
                  ))}
                </Pie>
                <Tooltip content={<CustomPieTooltip />} />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={barChartData} margin={{ top: 10, right: 10, left: -20, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="#1E293B" vertical={false} />
                <XAxis dataKey="name" stroke="#64748B" fontSize={11} tickLine={false} />
                <YAxis stroke="#64748B" fontSize={11} tickLine={false} />
                <Tooltip content={<CustomBarTooltip />} />
                <Legend
                  verticalAlign="top"
                  align="right"
                  iconType="circle"
                  iconSize={8}
                  wrapperStyle={{ fontSize: '11px', paddingBottom: '10px' }}
                />
                <Bar dataKey="Cloud Synced (MB)" fill="#06B6D4" radius={[4, 4, 0, 0]} />
                <Bar dataKey="Local Device (MB)" fill="#64748B" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>

        {/* Right: Legend & Category Breakdown List */}
        <div className="lg:col-span-5 space-y-2">
          <p className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-2">
            Storage Share by Category
          </p>

          <div className="space-y-2 max-h-64 overflow-y-auto pr-1">
            {categoryData.map((cat) => {
              const percent = kpis.totalBytes > 0 ? ((cat.bytes / kpis.totalBytes) * 100).toFixed(1) : '0';
              return (
                <div
                  key={cat.name}
                  className="flex items-center justify-between p-2.5 rounded-xl bg-slate-950/40 border border-slate-800/80 hover:bg-slate-950/80 transition-colors text-xs"
                >
                  <div className="flex items-center gap-2.5 min-w-0">
                    <span
                      className="w-2.5 h-2.5 rounded-full shrink-0"
                      style={{ backgroundColor: cat.color }}
                    />
                    <div className="min-w-0">
                      <p className="font-medium text-slate-200 truncate">{cat.name}</p>
                      <p className="text-[11px] text-slate-500 font-mono">
                        {cat.count} {cat.count === 1 ? 'file' : 'files'}
                      </p>
                    </div>
                  </div>

                  <div className="text-right shrink-0 font-mono tabular-nums">
                    <p className="font-semibold text-slate-200">{formatFileSize(cat.bytes)}</p>
                    <p className="text-[11px] text-slate-500">{percent}%</p>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
};
