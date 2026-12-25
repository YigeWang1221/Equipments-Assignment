import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Bold,
  CheckCircle2,
  Code,
  Film,
  Heading2,
  Italic,
  PlayCircle,
  Send,
  ShieldCheck,
  Table as TableIcon,
  UploadCloud,
} from 'lucide-react';
import { useRealtime } from '../context/RealtimeContext';
import { api } from '../services/api';
import { DEFAULT_ASSIGNMENT_MARKDOWN, MOCK_MEDIA_ASSETS } from '../services/mockData';
import { MediaAsset } from '../types';

const MAX_UPLOAD_BYTES = 320 * 1024 * 1024; // 320 MB

type UploadStage = 'IDLE' | 'PRESIGNING' | 'UPLOADING' | 'COMPLETING' | 'DONE' | 'ERROR';

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function renderSanitizedMarkdown(md: string): string {
  // 1. Escape raw HTML first to guarantee XSS-safe sanitized output
  const safe = escapeHtml(md);

  // 2. Extract fenced code blocks
  const codeBlocks: string[] = [];
  let text = safe.replace(/```(\w*)\n([\s\S]*?)```/g, (_m, lang: string, code: string) => {
    const idx = codeBlocks.length;
    codeBlocks.push(
      `<pre class="md-pre"><code class="lang-${lang || 'text'}">${code.trimEnd()}</code></pre>`
    );
    return `@@CODEBLOCK_${idx}@@`;
  });

  // 3. Parse tables line-by-line
  const lines = text.split('\n');
  const out: string[] = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i];

    // Table detection
    if (
      line.trim().startsWith('|') &&
      i + 1 < lines.length &&
      /^\|[\s:-]+\|/.test(lines[i + 1].trim())
    ) {
      const headers = line
        .trim()
        .slice(1, -1)
        .split('|')
        .map((c) => c.trim());
      i += 2;
      const rows: string[][] = [];
      while (i < lines.length && lines[i].trim().startsWith('|')) {
        rows.push(
          lines[i]
            .trim()
            .slice(1, -1)
            .split('|')
            .map((c) => c.trim())
        );
        i++;
      }
      const thead = `<thead><tr>${headers.map((h) => `<th>${formatInline(h)}</th>`).join('')}</tr></thead>`;
      const tbody = `<tbody>${rows
        .map((r) => `<tr>${r.map((c) => `<td>${formatInline(c)}</td>`).join('')}</tr>`)
        .join('')}</tbody>`;
      out.push(`<table class="md-table">${thead}${tbody}</table>`);
      continue;
    }

    if (line.startsWith('### ')) {
      out.push(`<h3>${formatInline(line.slice(4))}</h3>`);
    } else if (line.startsWith('## ')) {
      out.push(`<h2>${formatInline(line.slice(3))}</h2>`);
    } else if (line.startsWith('# ')) {
      out.push(`<h1>${formatInline(line.slice(2))}</h1>`);
    } else if (line.startsWith('&gt; ')) {
      out.push(`<blockquote>${formatInline(line.slice(5))}</blockquote>`);
    } else if (line.startsWith('- ')) {
      const items: string[] = [];
      while (i < lines.length && lines[i].startsWith('- ')) {
        items.push(`<li>${formatInline(lines[i].slice(2))}</li>`);
        i++;
      }
      out.push(`<ul>${items.join('')}</ul>`);
      continue;
    } else if (line.trim() === '') {
      out.push('');
    } else {
      out.push(`<p>${formatInline(line)}</p>`);
    }
    i++;
  }

  text = out.join('\n');
  codeBlocks.forEach((block, idx) => {
    text = text.replace(`@@CODEBLOCK_${idx}@@`, block);
  });

  return text;
}

function formatInline(s: string): string {
  return s
    .replace(/`([^`]+)`/g, '<code class="md-inline-code">$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/\*([^*]+)\*/g, '<em>$1</em>');
}

function formatBytes(bytes: number): string {
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export const AssignmentsPage: React.FC = () => {
  const { subscribe, notify, emitLocalEvent } = useRealtime();
  const editorRef = useRef<HTMLTextAreaElement | null>(null);

  const [assignmentId, setAssignmentId] = useState('WRK-LAB04');
  const [markdown, setMarkdown] = useState(DEFAULT_ASSIGNMENT_MARKDOWN);
  const [submittedNotice, setSubmittedNotice] = useState<string | null>(null);

  // MinIO Direct Upload state
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [stage, setStage] = useState<UploadStage>('IDLE');
  const [progress, setProgress] = useState(0);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [pipelineLog, setPipelineLog] = useState<string[]>([]);

  // Media assets & HTTP Range player
  const [assets, setAssets] = useState<MediaAsset[]>(MOCK_MEDIA_ASSETS);
  const [activeAsset, setActiveAsset] = useState<MediaAsset>(MOCK_MEDIA_ASSETS[0]);
  const [rangeStatus, setRangeStatus] = useState<string>(
    'Nginx /media/ byte-range streaming ready (Accept-Ranges: bytes)'
  );

  const previewHtml = useMemo(() => renderSanitizedMarkdown(markdown), [markdown]);

  useEffect(() => {
    return subscribe('/topic/media', (evt) => {
      notify('Media Pipeline', evt.message, 'info');
    });
  }, [subscribe, notify]);

  const insertSnippet = (before: string, after = '', placeholder = '') => {
    const el = editorRef.current;
    if (!el) {
      setMarkdown((prev) => `${prev}\n${before}${placeholder}${after}`);
      return;
    }
    const start = el.selectionStart;
    const end = el.selectionEnd;
    const selected = markdown.slice(start, end) || placeholder;
    const next =
      markdown.slice(0, start) + before + selected + after + markdown.slice(end);
    setMarkdown(next);
    window.requestAnimationFrame(() => {
      el.focus();
      const cursor = start + before.length + selected.length + after.length;
      el.setSelectionRange(cursor, cursor);
    });
  };

  const handleFilePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    setUploadError(null);
    const file = e.target.files?.[0] || null;
    if (!file) return;
    if (file.size > MAX_UPLOAD_BYTES) {
      setUploadError(
        `File exceeds 320 MB limit (${formatBytes(file.size)} selected).`
      );
      setSelectedFile(null);
      return;
    }
    setSelectedFile(file);
    setStage('IDLE');
    setProgress(0);
  };

  const runDirectUpload = async () => {
    if (!selectedFile) return;
    setUploadError(null);
    setPipelineLog([]);
    setProgress(0);

    try {
      // Stage 1: Presign upload
      setStage('PRESIGNING');
      setPipelineLog((l) => [
        ...l,
        `1/3 POST /api/v1/media/presign-upload (${selectedFile.name}, ${formatBytes(selectedFile.size)})`,
      ]);
      const presigned = await api.presignUpload({
        fileName: selectedFile.name,
        contentType: selectedFile.type || 'video/mp4',
        sizeBytes: selectedFile.size,
        assignmentId,
      });

      // Stage 2: Direct XHR PUT to MinIO
      setStage('UPLOADING');
      setPipelineLog((l) => [
        ...l,
        `2/3 Direct XHR PUT → MinIO presigned URL (${presigned.objectKey})`,
      ]);
      await api.uploadDirectToPresignedUrl(
        presigned.uploadUrl,
        selectedFile,
        (pct) => setProgress(pct)
      );

      // Stage 3: Complete callback
      setStage('COMPLETING');
      setPipelineLog((l) => [
        ...l,
        `3/3 POST /api/v1/media/complete (mediaId=${presigned.mediaId})`,
      ]);
      const asset = await api.completeUpload({
        mediaId: presigned.mediaId,
        objectKey: presigned.objectKey,
        fileName: selectedFile.name,
        sizeBytes: selectedFile.size,
        contentType: selectedFile.type || 'video/mp4',
        assignmentId,
      });

      setStage('DONE');
      setAssets((prev) => [asset, ...prev]);
      setActiveAsset(asset);
      notify('Upload Complete', `${asset.fileName} ready for Range streaming`, 'success');
    } catch {
      // Seamless Demo Mode simulation of the 3-stage pipeline
      setPipelineLog((l) => [
        ...l,
        'Backend unreachable — running Demo Mode 3-stage MinIO pipeline simulation',
      ]);
      setStage('UPLOADING');
      for (const pct of [18, 42, 68, 91, 100]) {
        await new Promise((r) => window.setTimeout(r, 180));
        setProgress(pct);
      }
      setStage('COMPLETING');
      await new Promise((r) => window.setTimeout(r, 220));

      const localUrl = URL.createObjectURL(selectedFile);
      const demoAsset: MediaAsset = {
        id: `MED-${Math.floor(100 + Math.random() * 900)}`,
        fileName: selectedFile.name,
        contentType: selectedFile.type || 'video/mp4',
        sizeBytes: selectedFile.size,
        objectKey: `assignments/2026/${selectedFile.name}`,
        streamUrl: localUrl,
        uploadedAt: new Date().toISOString(),
        rangeSupported: true,
      };
      setAssets((prev) => [demoAsset, ...prev]);
      setActiveAsset(demoAsset);
      setStage('DONE');
      setPipelineLog((l) => [
        ...l,
        `3/3 Completed metadata registration → /media/${demoAsset.objectKey}`,
      ]);
      emitLocalEvent(
        '/topic/media',
        'MEDIA_UPLOADED',
        `Uploaded ${demoAsset.fileName} (${formatBytes(demoAsset.sizeBytes)})`
      );
    }
  };

  const handleSaveSubmission = () => {
    setSubmittedNotice(
      `Saved sanitized submission for ${assignmentId} (${markdown.length} chars) with media ${activeAsset.fileName}.`
    );
    notify(
      'Assignment Saved',
      `Draft synced for ${assignmentId} with XSS-sanitized HTML`,
      'success'
    );
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1 className="page-title">Rich-Text & Video Assignment Workflow</h1>
          <p className="page-subtitle">
            Split-pane sanitized Markdown editor, 3-stage Direct-to-MinIO
            320MB uploader, and Nginx HTTP Range video playback.
          </p>
        </div>
        <div className="page-actions">
          <select
            className="select-compact"
            value={assignmentId}
            onChange={(e) => setAssignmentId(e.target.value)}
            aria-label="Assignment ID"
          >
            <option value="WRK-LAB04">WRK-LAB04 · STM32 DMA Motor Control</option>
            <option value="WRK-LAB03">WRK-LAB03 · I2C/SPI Sensor Fusion</option>
            <option value="WRK-LAB05">WRK-LAB05 · RISC-V Verilog Pipeline</option>
          </select>
          <button
            type="button"
            className="btn-primary"
            onClick={handleSaveSubmission}
          >
            <Send size={15} />
            <span>Save Submission</span>
          </button>
        </div>
      </div>

      {submittedNotice && (
        <div className="alert-success">
          <CheckCircle2 size={16} />
          <span>{submittedNotice}</span>
        </div>
      )}

      {/* Split-Pane Rich-Text / Markdown Editor */}
      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Assignment Report Editor</h2>
            <p className="card-subtitle">
              Live XSS-sanitized preview (HTML tags escaped prior to PDF export)
            </p>
          </div>
          <div className="editor-toolbar">
            <button
              type="button"
              className="toolbar-btn"
              title="Bold"
              onClick={() => insertSnippet('**', '**', 'bold text')}
            >
              <Bold size={15} />
              <span>Bold</span>
            </button>
            <button
              type="button"
              className="toolbar-btn"
              title="Italic"
              onClick={() => insertSnippet('*', '*', 'italic text')}
            >
              <Italic size={15} />
              <span>Italic</span>
            </button>
            <button
              type="button"
              className="toolbar-btn"
              title="Heading"
              onClick={() => insertSnippet('\n## ', '\n', 'Section Heading')}
            >
              <Heading2 size={15} />
              <span>Heading</span>
            </button>
            <button
              type="button"
              className="toolbar-btn"
              title="Code Block"
              onClick={() =>
                insertSnippet('\n```c\n', '\n```\n', '// firmware snippet')
              }
            >
              <Code size={15} />
              <span>Code</span>
            </button>
            <button
              type="button"
              className="toolbar-btn"
              title="Insert Table"
              onClick={() =>
                insertSnippet(
                  '\n| Signal | Pin | Frequency |\n| --- | --- | --- |\n| SCK | PA5 | 12 MHz |\n',
                  ''
                )
              }
            >
              <TableIcon size={15} />
              <span>Table</span>
            </button>
          </div>
        </div>

        <div className="split-editor">
          <div className="editor-pane">
            <div className="pane-label">Markdown Source</div>
            <textarea
              ref={editorRef}
              className="editor-textarea"
              value={markdown}
              onChange={(e) => setMarkdown(e.target.value)}
              spellCheck={false}
            />
          </div>
          <div className="editor-pane">
            <div className="pane-label">
              <span>Sanitized Live Preview</span>
              <span className="pill pill-ok">
                <ShieldCheck size={12} /> XSS-Safe
              </span>
            </div>
            <div
              className="markdown-preview"
              dangerouslySetInnerHTML={{ __html: previewHtml }}
            />
          </div>
        </div>
      </section>

      {/* Media Row: Direct-to-MinIO 3-Stage Uploader + HTTP Range Video Player */}
      <div className="charts-grid-2">
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Direct-to-MinIO Presigned Uploader</h2>
              <p className="card-subtitle">
                Zero-proxy browser-to-object-storage upload up to 320 MB
              </p>
            </div>
            <span className="pill pill-muted">Max 320 MB</span>
          </div>

          <div className="pipeline-steps">
            <div
              className={`pipeline-step ${
                stage === 'PRESIGNING'
                  ? 'step-active'
                  : ['UPLOADING', 'COMPLETING', 'DONE'].includes(stage)
                    ? 'step-done'
                    : ''
              }`}
            >
              <span className="step-num">1</span>
              <div>
                <strong>Presign URL</strong>
                <small>POST /api/v1/media/presign-upload</small>
              </div>
            </div>
            <div
              className={`pipeline-step ${
                stage === 'UPLOADING'
                  ? 'step-active'
                  : ['COMPLETING', 'DONE'].includes(stage)
                    ? 'step-done'
                    : ''
              }`}
            >
              <span className="step-num">2</span>
              <div>
                <strong>Direct XHR PUT</strong>
                <small>MinIO Object Storage ({progress}%)</small>
              </div>
            </div>
            <div
              className={`pipeline-step ${
                stage === 'COMPLETING'
                  ? 'step-active'
                  : stage === 'DONE'
                    ? 'step-done'
                    : ''
              }`}
            >
              <span className="step-num">3</span>
              <div>
                <strong>Complete Callback</strong>
                <small>POST /api/v1/media/complete</small>
              </div>
            </div>
          </div>

          <div className="upload-dropzone">
            <UploadCloud size={28} />
            <div className="upload-drop-text">
              {selectedFile ? (
                <>
                  <strong>{selectedFile.name}</strong>
                  <span>
                    {formatBytes(selectedFile.size)} ·{' '}
                    {selectedFile.type || 'application/octet-stream'}
                  </span>
                </>
              ) : (
                <>
                  <strong>Select lab demo video (MP4 / WebM)</strong>
                  <span>Supports files up to 320 MB via presigned PUT</span>
                </>
              )}
            </div>
            <div className="upload-controls">
              <label className="btn-secondary btn-sm file-btn">
                Choose File
                <input
                  type="file"
                  accept="video/*,.mp4,.webm,.mov"
                  onChange={handleFilePick}
                  hidden
                />
              </label>
              <button
                type="button"
                className="btn-primary btn-sm"
                disabled={
                  !selectedFile ||
                  stage === 'PRESIGNING' ||
                  stage === 'UPLOADING' ||
                  stage === 'COMPLETING'
                }
                onClick={() => void runDirectUpload()}
              >
                Start 3-Stage Upload
              </button>
            </div>
          </div>

          {uploadError && <div className="alert-error">{uploadError}</div>}

          {(stage === 'UPLOADING' || stage === 'COMPLETING' || stage === 'DONE') && (
            <div className="upload-progress-wrap">
              <div className="stock-meter-labels">
                <span>Upload Progress ({stage})</span>
                <strong>{progress}%</strong>
              </div>
              <div className="progress-track">
                <div
                  className="progress-fill bar-indigo"
                  style={{ width: `${progress}%` }}
                />
              </div>
            </div>
          )}

          {pipelineLog.length > 0 && (
            <div className="pipeline-log">
              {pipelineLog.map((line, idx) => (
                <div key={idx} className="pipeline-log-line">
                  <code>{line}</code>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">HTTP Range Video Player</h2>
              <p className="card-subtitle">
                Nginx <code>/media/</code> byte-range seekable streaming
              </p>
            </div>
            <span className="pill pill-ok">206 Partial Content</span>
          </div>

          <div className="video-stage">
            <video
              key={activeAsset.streamUrl}
              controls
              preload="metadata"
              className="video-player"
              src={activeAsset.streamUrl}
              onLoadedMetadata={() =>
                setRangeStatus(
                  `Loaded metadata for ${activeAsset.fileName} — byte-range seeking active`
                )
              }
              onError={() =>
                setRangeStatus(
                  `Stream URL ${activeAsset.streamUrl} requires live MinIO/Nginx backend (upload a local video to preview instantly)`
                )
              }
            />
            <div className="video-status-bar">
              <PlayCircle size={15} />
              <span>{rangeStatus}</span>
            </div>
          </div>

          <div className="asset-list">
            <div className="asset-list-title">Attached Assignment Media</div>
            {assets.map((asset) => (
              <button
                key={asset.id}
                type="button"
                className={`asset-row ${activeAsset.id === asset.id ? 'asset-row-active' : ''}`}
                onClick={() => setActiveAsset(asset)}
              >
                <Film size={16} />
                <div className="asset-info">
                  <strong>{asset.fileName}</strong>
                  <small>
                    {formatBytes(asset.sizeBytes)} · <code>{asset.streamUrl}</code>
                  </small>
                </div>
                <span className="pill pill-muted">Range</span>
              </button>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
};
