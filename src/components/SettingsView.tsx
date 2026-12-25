import React, {useRef, useState} from 'react';
import {
  Check,
  Download,
  Edit3,
  History,
  Lock,
  Plus,
  RefreshCw,
  Search,
  Shield,
  Trash2,
  Upload,
  Wifi,
  X,
} from 'lucide-react';
import {
  DATE_FORMAT_META,
  EDGE_COLORS,
  EDGE_LINE_STYLES,
  THEME_PALETTES,
} from '../data/themes';
import {
  getLanguageCompleteness,
  REGIONAL_PROFILES,
  SUPPORTED_LANGUAGES,
} from '../domain/kinshipCatalog';
import {
  AppDateFormat,
  AppPreferences,
  AppThemePalette,
  ConnectionStyleConfig,
  CustomRelationTemplate,
  EdgeColorToken,
  EdgeLineStyle,
  FamilySpace,
  Person,
  PreSyncBackupRecord,
  SpaceKind,
  ThemeMode,
  VisualMode,
} from '../types/models';
import {RelateMeSnapshot} from '../domain/syncAndBackup';
import {IncomingReviewSource, LanWifiSyncPanel} from './LanWifiSyncPanel';
import {PWAInstallButton} from './PWAComponents';

interface SettingsViewProps {
  preferences: AppPreferences;
  spaces: FamilySpace[];
  activeSpace: FamilySpace;
  personsInActiveSpace: Person[];
  relationshipCount: number;
  customTemplates: CustomRelationTemplate[];
  preSyncBackups: PreSyncBackupRecord[];
  onUpdatePrefs: (patch: Partial<AppPreferences>) => void;
  onUpdateConnectionStyles: (next: ConnectionStyleConfig) => void;
  onSwitchSpace: (spaceId: string) => void;
  onCreateSpace: (name: string, kind: SpaceKind) => void;
  onRenameSpace: (spaceId: string, newName: string) => void;
  onDeleteSpace: (spaceId: string) => void;
  onUpdateSpaceSelf: (spaceId: string, selfPersonId: string) => void;
  onAddTemplate: () => void;
  onEditTemplate: (tpl: CustomRelationTemplate) => void;
  onDeleteTemplate: (tplId: string) => void;
  onSetPin: (pin: string) => Promise<void>;
  onDisablePin: () => void;
  onLockNow: () => void;
  onExportPlain: () => void;
  onExportEncrypted: (passphrase: string) => Promise<void>;
  onImportText: (rawText: string) => void;
  onSavePreSyncBackup: (label: string) => void;
  onRestorePreSyncBackup: (backupId: string) => void;
  onDeletePreSyncBackup: (backupId: string) => void;
  onLoadSample: () => void;
  onResetWorkspace: () => void;
  wsConnected: boolean;
  syncRefreshToken: number;
  onOpenWifiReview: (snapshot: RelateMeSnapshot, source: IncomingReviewSource) => void;
  onNotify: (message: string, tone?: 'info' | 'success' | 'warning' | 'error') => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  preferences,
  spaces,
  activeSpace,
  personsInActiveSpace,
  relationshipCount,
  customTemplates,
  preSyncBackups,
  onUpdatePrefs,
  onUpdateConnectionStyles,
  onSwitchSpace,
  onCreateSpace,
  onRenameSpace,
  onDeleteSpace,
  onUpdateSpaceSelf,
  onAddTemplate,
  onEditTemplate,
  onDeleteTemplate,
  onSetPin,
  onDisablePin,
  onLockNow,
  onExportPlain,
  onExportEncrypted,
  onImportText,
  onSavePreSyncBackup,
  onRestorePreSyncBackup,
  onDeletePreSyncBackup,
  onLoadSample,
  onResetWorkspace,
  wsConnected,
  syncRefreshToken,
  onOpenWifiReview,
  onNotify,
}) => {
  const [newSpaceName, setNewSpaceName] = useState('');
  const [newSpaceKind, setNewSpaceKind] = useState<SpaceKind>(SpaceKind.ALTERNATE);
  const [renamingSpaceId, setRenamingSpaceId] = useState<string | null>(null);
  const [renameDraft, setRenameDraft] = useState('');
  const [pinInput, setPinInput] = useState('');
  const [pinError, setPinError] = useState('');
  const [backupPassphrase, setBackupPassphrase] = useState('');
  const [settingsQuery, setSettingsQuery] = useState('');
  const [showTroubleshooting, setShowTroubleshooting] = useState(false);
  const fileRef = useRef<HTMLInputElement>(null);

  const matchSection = (keywords: string) => {
    const q = settingsQuery.trim().toLowerCase();
    if (!q) return true;
    return keywords.toLowerCase().includes(q);
  };

  const handleToggleComparison = (code: string) => {
    const exists = preferences.comparisonLanguages.includes(code);
    const next = exists
      ? preferences.comparisonLanguages.filter((c) => c !== code)
      : [...preferences.comparisonLanguages, code];
    onUpdatePrefs({comparisonLanguages: next});
  };

  const handleSavePin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!/^\d{4,6}$/.test(pinInput.trim())) {
      setPinError('Enter a 4 to 6 digit numeric PIN.');
      return;
    }
    setPinError('');
    await onSetPin(pinInput.trim());
    setPinInput('');
  };

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        onImportText(reader.result);
      }
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const connRows: {key: Exclude<keyof ConnectionStyleConfig, 'nonBioOverrideStyle'>; label: string}[] = [
    {key: 'parentChild', label: 'Parent → Child'},
    {key: 'partnership', label: 'Spouse / Partner'},
    {key: 'guardianship', label: 'Guardian → Ward'},
    {key: 'siblingFallback', label: 'Sibling'},
    {key: 'customDefault', label: 'Custom Relationship'},
  ];

  const primaryCompleteness = getLanguageCompleteness(preferences.primaryLanguage);
  const secondaryCompleteness = getLanguageCompleteness(preferences.secondaryLanguage);

  const sectionFlags = {
    account: matchSection('profile account display name stats overview workspace'),
    spaces: matchSection('spaces alternate boards trees reference person you friends rename delete create switch family'),
    language: matchSection('language region cultural tradition regional multilingual kinship primary secondary comparison rtl arabic urdu'),
    appearance: matchSection('appearance display theme brightness palette dark light system date format heritage navy botanical sage royal orchid sunset terracotta ocean horizon classic espresso rtl'),
    treeStyles: matchSection('family tree connections visualization star orbit network ring classic connection forms templates custom line style color non biological adoptive step foster'),
    security: matchSection('security privacy pin lock blur shield screen password pbkdf2 aes cooldown'),
    sync: matchSection('backup restore export import lan wifi sync snapshot pre-sync history troubleshooting encrypted pwa desktop install reset sample'),
  };

  const anyVisible = Object.values(sectionFlags).some(Boolean);

  return (
    <div className="mx-auto max-w-4xl space-y-6 pb-14">
      <div className="flex flex-col gap-4 border-b border-[var(--rm-border)] pb-5 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-[var(--rm-ink)]">Settings</h1>
          <p className="mt-1 text-sm text-[var(--rm-ink-muted)]">
            All Relate-Me spaces, languages, cultural traditions, tree modes, connection forms, privacy & sync tools.
          </p>
        </div>
        <div className="relative w-full sm:w-80 shrink-0">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--rm-ink-muted)]" />
          <input
            type="search"
            value={settingsQuery}
            onChange={(e) => setSettingsQuery(e.target.value)}
            placeholder="Search settings (theme, region, rtl, forms...)"
            aria-label="Search settings"
            className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] py-2 pl-9 pr-3 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
          />
        </div>
      </div>

      {/* PROFILE HEADER & STATS */}
      {sectionFlags.account && (
        <section className="flex flex-col justify-between gap-4 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 sm:flex-row sm:items-center">
          <div className="flex-1 min-w-0">
            <label className="mb-1 block text-[11px] font-medium text-[var(--rm-ink-muted)]">
              Workspace Owner Display Name
            </label>
            <input
              type="text"
              value={preferences.displayName}
              onChange={(e) => onUpdatePrefs({displayName: e.target.value})}
              className="w-full max-w-xs rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-1.5 text-sm font-semibold text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
            />
          </div>
          <div className="flex flex-wrap items-center gap-4 text-xs tabular-nums">
            <div>
              <p className="font-mono-num text-lg font-bold text-[var(--rm-ink)]">{spaces.length}</p>
              <p className="text-[var(--rm-ink-muted)]">Spaces</p>
            </div>
            <div className="h-7 w-px bg-[var(--rm-border)]" />
            <div>
              <p className="font-mono-num text-lg font-bold text-[var(--rm-ink)]">{personsInActiveSpace.length}</p>
              <p className="text-[var(--rm-ink-muted)]">People</p>
            </div>
            <div className="h-7 w-px bg-[var(--rm-border)]" />
            <div>
              <p className="font-mono-num text-lg font-bold text-[var(--rm-ink)]">{relationshipCount}</p>
              <p className="text-[var(--rm-ink-muted)]">Links</p>
            </div>
            <div className="h-7 w-px bg-[var(--rm-border)]" />
            <div>
              <p className="font-mono-num text-lg font-bold text-[var(--rm-ink)]">{customTemplates.length}</p>
              <p className="text-[var(--rm-ink-muted)]">Forms</p>
            </div>
          </div>
        </section>
      )}

      {/* SPACES & ALTERNATE BOARDS */}
      {sectionFlags.spaces && (
        <section className="space-y-4 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
          <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Spaces & Alternate Boards</h2>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            {spaces.map((sp) => {
              const isRenaming = renamingSpaceId === sp.id;
              return (
                <div
                  key={sp.id}
                  className={`rounded-lg border p-3.5 transition ${
                    sp.id === activeSpace.id
                      ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)]/35'
                      : 'border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/40 hover:border-[var(--rm-primary)]/40'
                  }`}
                >
                  {isRenaming ? (
                    <form
                      className="flex items-center gap-1.5"
                      onSubmit={(e) => {
                        e.preventDefault();
                        if (renameDraft.trim()) {
                          onRenameSpace(sp.id, renameDraft.trim());
                        }
                        setRenamingSpaceId(null);
                      }}
                    >
                      <input
                        autoFocus
                        value={renameDraft}
                        onChange={(e) => setRenameDraft(e.target.value)}
                        className="min-w-0 flex-1 rounded border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2 py-1 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                      />
                      <button type="submit" className="rounded p-1 text-[var(--rm-living)] hover:bg-[var(--rm-surface-alt)] cursor-pointer" aria-label="Save space name">
                        <Check className="h-3.5 w-3.5" />
                      </button>
                      <button type="button" onClick={() => setRenamingSpaceId(null)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer" aria-label="Cancel rename">
                        <X className="h-3.5 w-3.5" />
                      </button>
                    </form>
                  ) : (
                    <div className="flex items-start justify-between gap-2">
                      <button
                        type="button"
                        onClick={() => onSwitchSpace(sp.id)}
                        className="min-w-0 flex-1 text-left cursor-pointer"
                      >
                        <p className="truncate text-sm font-semibold text-[var(--rm-ink)]">{sp.spaceName}</p>
                        <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">
                          {sp.kind === SpaceKind.FAMILY ? 'Family Space' : 'Alternate Space · Friends & Custom'}
                          {sp.id === activeSpace.id ? ' · Active' : ''}
                        </p>
                      </button>
                      <div className="flex items-center gap-1 shrink-0">
                        <button
                          type="button"
                          onClick={() => {
                            setRenamingSpaceId(sp.id);
                            setRenameDraft(sp.spaceName);
                          }}
                          className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                          aria-label="Rename space"
                        >
                          <Edit3 className="h-3.5 w-3.5" />
                        </button>
                        {spaces.length > 1 && (
                          <button
                            type="button"
                            onClick={() => onDeleteSpace(sp.id)}
                            className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer"
                            aria-label="Delete space"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          <div className="grid grid-cols-1 gap-4 border-t border-[var(--rm-border)] pt-4 md:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Reference Person (“You”) in {activeSpace.spaceName}
              </label>
              <select
                value={activeSpace.selfPersonId || ''}
                onChange={(e) => onUpdateSpaceSelf(activeSpace.id, e.target.value)}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
              >
                <option value="">Not selected</option>
                {personsInActiveSpace.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.fullName}
                  </option>
                ))}
              </select>
            </div>

            <form
              className="flex items-end gap-2"
              onSubmit={(e) => {
                e.preventDefault();
                if (!newSpaceName.trim()) return;
                onCreateSpace(newSpaceName.trim(), newSpaceKind);
                setNewSpaceName('');
              }}
            >
              <div className="flex-1">
                <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                  Create New Space
                </label>
                <input
                  type="text"
                  value={newSpaceName}
                  onChange={(e) => setNewSpaceName(e.target.value)}
                  placeholder="e.g., College Circle"
                  className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                />
              </div>
              <select
                value={newSpaceKind}
                onChange={(e) => setNewSpaceKind(e.target.value as SpaceKind)}
                className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2 py-2 text-xs text-[var(--rm-ink)]"
                aria-label="Space kind"
              >
                <option value={SpaceKind.ALTERNATE}>Alternate</option>
                <option value={SpaceKind.FAMILY}>Family</option>
              </select>
              <button
                type="submit"
                className="flex items-center gap-1 rounded-lg bg-[var(--rm-primary)] px-3 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer shrink-0"
              >
                <Plus className="h-3.5 w-3.5" />
                Add
              </button>
            </form>
          </div>
        </section>
      )}

      {/* LANGUAGE & REGION */}
      {sectionFlags.language && (
        <section className="space-y-4 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
          <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Language & Region</h2>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <div className="mb-1 flex items-center justify-between text-xs">
                <label className="font-medium text-[var(--rm-ink-muted)]">Primary Language</label>
                <span className="font-mono-num text-[var(--rm-secondary)]">{primaryCompleteness}% terms</span>
              </div>
              <select
                value={preferences.primaryLanguage}
                onChange={(e) => onUpdatePrefs({primaryLanguage: e.target.value})}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
              >
                {SUPPORTED_LANGUAGES.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.name} ({l.nativeName}) · {getLanguageCompleteness(l.code)}%
                  </option>
                ))}
              </select>
            </div>
            <div>
              <div className="mb-1 flex items-center justify-between text-xs">
                <label className="font-medium text-[var(--rm-ink-muted)]">Secondary Calling Language</label>
                <span className="font-mono-num text-[var(--rm-secondary)]">{secondaryCompleteness}% terms</span>
              </div>
              <select
                value={preferences.secondaryLanguage}
                onChange={(e) => onUpdatePrefs({secondaryLanguage: e.target.value})}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
              >
                {SUPPORTED_LANGUAGES.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.name} ({l.nativeName}) · {getLanguageCompleteness(l.code)}%
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="border-t border-[var(--rm-border)] pt-4">
            <label className="mb-2 block text-xs font-medium text-[var(--rm-ink-muted)]">
              Regional Cultural Tradition
            </label>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-3">
              {REGIONAL_PROFILES.map((rp) => {
                const active = (preferences.regionalProfile || 'IN-TN') === rp.id;
                return (
                  <button
                    key={rp.id}
                    type="button"
                    onClick={() => onUpdatePrefs({regionalProfile: rp.id})}
                    className={`rounded-lg border p-3 text-left transition cursor-pointer ${
                      active
                        ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)]/35'
                        : 'border-[var(--rm-border)] hover:border-[var(--rm-primary)]/40'
                    }`}
                  >
                    <p className="text-xs font-semibold text-[var(--rm-ink)]">{rp.name}</p>
                    <p className="mt-0.5 text-[11px] leading-snug text-[var(--rm-ink-muted)]">{rp.description}</p>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="border-t border-[var(--rm-border)] pt-4">
            <p className="mb-2 text-xs font-medium text-[var(--rm-ink-muted)]">
              Comparison Languages ({preferences.comparisonLanguages.length} selected in Discover)
            </p>
            <div className="flex flex-wrap gap-2">
              {SUPPORTED_LANGUAGES.map((l) => {
                const active = preferences.comparisonLanguages.includes(l.code);
                return (
                  <button
                    key={l.code}
                    type="button"
                    onClick={() => handleToggleComparison(l.code)}
                    className={`rounded-lg border px-3 py-1.5 text-xs transition cursor-pointer ${
                      active
                        ? 'border-[var(--rm-secondary)] bg-[var(--rm-secondary-container)]/60 font-semibold text-[var(--rm-ink)]'
                        : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)]'
                    }`}
                  >
                    {l.name}
                  </button>
                );
              })}
            </div>
          </div>
        </section>
      )}

      {/* APPEARANCE & DISPLAY */}
      {sectionFlags.appearance && (
        <section className="space-y-5 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Appearance & Display</h2>
            <div className="flex items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] p-1">
              {([ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM] as ThemeMode[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdatePrefs({themeMode: mode})}
                  className={`rounded-md px-3 py-1.5 text-xs font-medium capitalize transition cursor-pointer ${
                    preferences.themeMode === mode
                      ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                      : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  {mode.toLowerCase()}
                </button>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {THEME_PALETTES.map((pal) => {
              const active = preferences.palette === pal.id;
              return (
                <button
                  key={pal.id}
                  type="button"
                  onClick={() => onUpdatePrefs({palette: pal.id as AppThemePalette})}
                  className={`rounded-lg border p-3.5 text-left transition cursor-pointer ${
                    active
                      ? 'border-[var(--rm-primary)] ring-1 ring-[var(--rm-primary)]/30 bg-[var(--rm-surface-alt)]/50'
                      : 'border-[var(--rm-border)] hover:border-[var(--rm-primary)]/40'
                  }`}
                >
                  <div className="flex items-center gap-1.5">
                    {pal.swatches.map((hex) => (
                      <span
                        key={hex}
                        className="h-4 w-4 rounded-full border border-black/10"
                        style={{backgroundColor: hex}}
                      />
                    ))}
                  </div>
                  <p className="mt-2 text-xs font-semibold text-[var(--rm-ink)]">{pal.name}</p>
                  <p className="mt-0.5 text-[11px] text-[var(--rm-ink-muted)]">{pal.description}</p>
                </button>
              );
            })}
          </div>

          <div className="grid grid-cols-1 gap-4 border-t border-[var(--rm-border)] pt-4 md:grid-cols-2">
            <div>
              <p className="mb-2 text-xs font-medium text-[var(--rm-ink-muted)]">Date Format</p>
              <div className="flex flex-wrap gap-2">
                {Object.values(AppDateFormat).map((fmt) => (
                  <button
                    key={fmt}
                    type="button"
                    onClick={() => onUpdatePrefs({dateFormat: fmt})}
                    className={`rounded-lg border px-3 py-2 text-xs transition cursor-pointer ${
                      preferences.dateFormat === fmt
                        ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)]/40 font-semibold text-[var(--rm-ink)]'
                        : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
                    }`}
                  >
                    <span className="font-mono-num">{DATE_FORMAT_META[fmt].label}</span>
                  </button>
                ))}
              </div>
            </div>

            <label className="flex items-center justify-between gap-4 rounded-lg border border-[var(--rm-border)] p-3.5 text-xs cursor-pointer">
              <div>
                <p className="font-semibold text-[var(--rm-ink)]">RTL Layout Mode</p>
                <p className="text-[var(--rm-ink-muted)]">Right-to-left layout for Arabic & Urdu calling terms.</p>
              </div>
              <input
                type="checkbox"
                checked={preferences.rtlPreviewEnabled}
                onChange={(e) => onUpdatePrefs({rtlPreviewEnabled: e.target.checked})}
                className="h-4 w-4 accent-[var(--rm-primary)]"
              />
            </label>
          </div>
        </section>
      )}

      {/* FAMILY TREE & CONNECTION FORMS */}
      {sectionFlags.treeStyles && (
        <section className="space-y-5 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
          <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Family Tree & Connections</h2>

          <div>
            <p className="mb-2 text-xs font-medium text-[var(--rm-ink-muted)]">
              Default Tree & Star Visualization
            </p>
            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-3">
              {(
                [
                  [VisualMode.TRADITIONAL_TREE, 'Classic Tree', 'Archival pedigree cards in generational layers'],
                  [VisualMode.NETWORK_GRAPH, 'Network Ring', 'Rounded hub capsules arranged in relation rings'],
                  [VisualMode.STAR_ORBIT, 'Star Orbit', 'Central Sun & orbiting planets in cosmic view'],
                ] as [VisualMode, string, string][]
              ).map(([mode, title, desc]) => {
                const active = (preferences.defaultVisualMode || VisualMode.TRADITIONAL_TREE) === mode;
                return (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => onUpdatePrefs({defaultVisualMode: mode})}
                    className={`rounded-lg border p-3 text-left transition cursor-pointer ${
                      active
                        ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)]/35'
                        : 'border-[var(--rm-border)] hover:border-[var(--rm-primary)]/40'
                    }`}
                  >
                    <p className="text-xs font-semibold text-[var(--rm-ink)]">{title}</p>
                    <p className="mt-0.5 text-[11px] text-[var(--rm-ink-muted)]">{desc}</p>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="border-t border-[var(--rm-border)] pt-4">
            <p className="mb-3 text-xs font-medium text-[var(--rm-ink-muted)]">
              Built-in Connection Line Styles & Non-Biological Override
            </p>
            <div className="space-y-2">
              {connRows.map((row) => {
                const spec = preferences.connectionStyles[row.key];
                return (
                  <div
                    key={row.key}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-[var(--rm-border)] px-3 py-2 text-xs"
                  >
                    <span className="font-medium text-[var(--rm-ink)]">{row.label}</span>
                    <div className="flex items-center gap-2">
                      <select
                        value={spec.colorToken}
                        onChange={(e) =>
                          onUpdateConnectionStyles({
                            ...preferences.connectionStyles,
                            [row.key]: {...spec, colorToken: e.target.value as EdgeColorToken},
                          })
                        }
                        className="rounded border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2 py-1 text-xs text-[var(--rm-ink)]"
                      >
                        {Object.entries(EDGE_COLORS).map(([k, v]) => (
                          <option key={k} value={k}>
                            {v.label}
                          </option>
                        ))}
                      </select>
                      <select
                        value={spec.lineStyle}
                        onChange={(e) =>
                          onUpdateConnectionStyles({
                            ...preferences.connectionStyles,
                            [row.key]: {...spec, lineStyle: e.target.value as EdgeLineStyle},
                          })
                        }
                        className="rounded border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2 py-1 text-xs text-[var(--rm-ink)]"
                      >
                        {Object.entries(EDGE_LINE_STYLES).map(([k, v]) => (
                          <option key={k} value={k}>
                            {v.label}
                          </option>
                        ))}
                      </select>
                    </div>
                  </div>
                );
              })}

              <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-dashed border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/30 px-3 py-2 text-xs">
                <div>
                  <span className="font-medium text-[var(--rm-ink)]">Non-Biological Override</span>
                  <span className="ml-2 text-[11px] text-[var(--rm-ink-muted)]">Adoptive, Step, Foster & Legal links</span>
                </div>
                <select
                  value={preferences.connectionStyles.nonBioOverrideStyle}
                  onChange={(e) =>
                    onUpdateConnectionStyles({
                      ...preferences.connectionStyles,
                      nonBioOverrideStyle: e.target.value as EdgeLineStyle,
                    })
                  }
                  className="rounded border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2 py-1 text-xs text-[var(--rm-ink)]"
                >
                  {Object.entries(EDGE_LINE_STYLES).map(([k, v]) => (
                    <option key={k} value={k}>
                      {v.label}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          </div>

          <div className="border-t border-[var(--rm-border)] pt-4">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="text-xs font-semibold text-[var(--rm-ink)]">
                  Custom Connection Forms ({customTemplates.length})
                </p>
                <p className="text-[11px] text-[var(--rm-ink-muted)]">
                  Reusable templates selectable when linking relationships.
                </p>
              </div>
              <button
                type="button"
                onClick={onAddTemplate}
                className="flex items-center gap-1 rounded-lg bg-[var(--rm-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
              >
                <Plus className="h-3.5 w-3.5" />
                New Form
              </button>
            </div>
            {customTemplates.length === 0 ? (
              <p className="rounded-lg border border-dashed border-[var(--rm-border)] p-4 text-center text-xs text-[var(--rm-ink-muted)]">
                No custom connection forms yet. Create forms like Mentor, Godparent, or Neighbor.
              </p>
            ) : (
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {customTemplates.map((tpl) => (
                  <div
                    key={tpl.id}
                    className="flex items-center justify-between gap-2 rounded-lg border border-[var(--rm-border)] px-3 py-2.5 text-xs"
                  >
                    <div className="flex items-center gap-2.5 min-w-0">
                      <span
                        className="h-3 w-3 rounded-full shrink-0"
                        style={{backgroundColor: EDGE_COLORS[tpl.colorToken].hex}}
                      />
                      <div className="min-w-0">
                        <p className="truncate font-semibold text-[var(--rm-ink)]">{tpl.name}</p>
                        <p className="truncate text-[11px] text-[var(--rm-ink-muted)]">
                          {tpl.forwardLabel}
                          {tpl.symmetric ? ' (symmetric)' : ` ↔ ${tpl.inverseLabel}`} · {EDGE_LINE_STYLES[tpl.lineStyle].label}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-1 shrink-0">
                      <button type="button" onClick={() => onEditTemplate(tpl)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer" aria-label="Edit form">
                        <Edit3 className="h-3.5 w-3.5" />
                      </button>
                      <button type="button" onClick={() => onDeleteTemplate(tpl.id)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer" aria-label="Delete form">
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </section>
      )}

      {/* SECURITY & PRIVACY */}
      {sectionFlags.security && (
        <section className="space-y-4 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
          <div className="flex items-center gap-2">
            <Shield className="h-4 w-4 text-[var(--rm-primary)]" />
            <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Security & Privacy</h2>
          </div>

          <p className="text-xs text-[var(--rm-ink-muted)]">
            Security Protections Active · AES-256-GCM encrypted backup vault · PBKDF2-HMAC-SHA256 PIN lock · Local-only isolation
          </p>

          <label className="flex items-center justify-between gap-4 rounded-lg border border-[var(--rm-border)] p-3.5 text-xs cursor-pointer">
            <div>
              <p className="font-semibold text-[var(--rm-ink)]">Screen Privacy Shield</p>
              <p className="text-[var(--rm-ink-muted)]">
                Lightly blurs names, avatars, and notes when viewing in public places.
              </p>
            </div>
            <input
              type="checkbox"
              checked={preferences.screenPrivacyEnabled}
              onChange={(e) => onUpdatePrefs({screenPrivacyEnabled: e.target.checked})}
              className="h-4 w-4 accent-[var(--rm-primary)]"
            />
          </label>

          <div className="rounded-lg border border-[var(--rm-border)] p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="text-xs font-semibold text-[var(--rm-ink)]">
                  App PIN Lock · {preferences.pinEnabled ? 'Enabled (PBKDF2-HMAC-SHA256)' : 'Disabled'}
                </p>
                <p className="mt-0.5 text-[11px] text-[var(--rm-ink-muted)]">
                  Salted 120,000-iteration hash stored locally with brute-force cooldown.
                </p>
              </div>
              {preferences.pinEnabled && (
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={onLockNow}
                    className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                  >
                    <Lock className="h-3.5 w-3.5" />
                    Lock App Now
                  </button>
                  <button
                    type="button"
                    onClick={onDisablePin}
                    className="rounded-lg border border-[var(--rm-error)]/40 px-3 py-1.5 text-xs font-medium text-[var(--rm-error)] hover:bg-[var(--rm-error-container)] cursor-pointer"
                  >
                    Disable
                  </button>
                </div>
              )}
            </div>
            <form onSubmit={handleSavePin} className="mt-3 flex flex-wrap items-center gap-2">
              <input
                type="password"
                inputMode="numeric"
                maxLength={6}
                value={pinInput}
                onChange={(e) => setPinInput(e.target.value.replace(/\D/g, ''))}
                placeholder={preferences.pinEnabled ? 'New 4–6 digit PIN' : 'Set 4–6 digit PIN'}
                className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-1.5 font-mono-num text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
              />
              <button
                type="submit"
                className="rounded-lg bg-[var(--rm-primary)] px-3.5 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
              >
                {preferences.pinEnabled ? 'Update PIN' : 'Enable PIN'}
              </button>
              {pinError && <span className="text-xs text-[var(--rm-error)]">{pinError}</span>}
            </form>
          </div>
        </section>
      )}

      {/* BACKUP, LAN SYNC & PRE-SYNC SNAPSHOTS */}
      {sectionFlags.sync && (
        <section className="space-y-4 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Wifi className="h-4 w-4 text-[var(--rm-primary)]" />
              <h2 className="text-lg font-semibold text-[var(--rm-ink)]">
                LAN / Wi-Fi Sync, Backups & Desktop App
              </h2>
            </div>
            <button
              type="button"
              onClick={() => setShowTroubleshooting((v) => !v)}
              className="text-xs font-medium text-[var(--rm-primary)] hover:underline cursor-pointer"
            >
              {showTroubleshooting ? 'Hide Troubleshooting' : 'Connection Troubleshooting'}
            </button>
          </div>

          <p className="text-xs leading-relaxed text-[var(--rm-ink-muted)]">
            Pair directly with <span className="font-semibold text-[var(--rm-ink)]">Relate-Me Android</span> over local Wi-Fi (port <span className="font-mono-num">8765</span>), or export standard / AES-256-GCM encrypted <span className="font-mono-num">LanSyncSnapshot</span> backups. Every sync opens Master Review before committing.
          </p>

          <LanWifiSyncPanel
            wsConnected={wsConnected}
            refreshToken={syncRefreshToken}
            onOpenReview={onOpenWifiReview}
            onNotify={onNotify}
          />

          {showTroubleshooting && (
            <div className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/50 p-3.5 text-xs text-[var(--rm-ink-muted)] space-y-1">
              <p className="font-semibold text-[var(--rm-ink)]">Offline File Backup Bridge</p>
              <p>• On Android Relate-Me, export a JSON or encrypted <span className="font-mono-num">LanSyncSnapshot</span> backup file if devices are on separate networks.</p>
              <p>• Use “Restore / Sync Diff” below to compare Desktop vs Imported records side-by-side.</p>
            </div>
          )}

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={onExportPlain}
              className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3.5 py-2 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
            >
              <Download className="h-3.5 w-3.5" />
              Export JSON Snapshot
            </button>
            <button
              type="button"
              onClick={() => fileRef.current?.click()}
              className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3.5 py-2 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
            >
              <Upload className="h-3.5 w-3.5" />
              Restore / Sync Diff
            </button>
            <button
              type="button"
              onClick={() => onSavePreSyncBackup('Manual checkpoint')}
              className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-3.5 py-2 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
            >
              <History className="h-3.5 w-3.5" />
              Save Checkpoint
            </button>
            <input
              ref={fileRef}
              type="file"
              accept=".json,application/json"
              onChange={handleFileChange}
              className="hidden"
            />
          </div>

          <form
            className="flex flex-wrap items-center gap-2 border-t border-[var(--rm-border)] pt-4"
            onSubmit={async (e) => {
              e.preventDefault();
              if (backupPassphrase.length < 4) return;
              await onExportEncrypted(backupPassphrase);
              setBackupPassphrase('');
            }}
          >
            <input
              type="password"
              value={backupPassphrase}
              onChange={(e) => setBackupPassphrase(e.target.value)}
              placeholder="Passphrase (min 4 chars) for AES-256 export"
              className="min-w-[260px] flex-1 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
            />
            <button
              type="submit"
              disabled={backupPassphrase.length < 4}
              className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--rm-on-primary)] disabled:opacity-45 cursor-pointer"
            >
              <Lock className="h-3.5 w-3.5" />
              Export Encrypted Backup
            </button>
          </form>

          {/* Automatic Pre-Sync Backups (max 10) */}
          <div className="border-t border-[var(--rm-border)] pt-4">
            <p className="mb-2 text-xs font-semibold text-[var(--rm-ink)]">
              Automatic Pre-Sync Backups ({preSyncBackups.length}/10)
            </p>
            {preSyncBackups.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">
                Checkpoints are saved automatically before every sync commit or when clicked above.
              </p>
            ) : (
              <div className="divide-y divide-[var(--rm-border)] rounded-lg border border-[var(--rm-border)]">
                {preSyncBackups.map((bk) => (
                  <div key={bk.id} className="flex items-center justify-between gap-2 px-3 py-2 text-xs">
                    <div className="min-w-0">
                      <p className="truncate font-medium text-[var(--rm-ink)]">{bk.label}</p>
                      <p className="font-mono-num text-[11px] text-[var(--rm-ink-muted)]">
                        {new Date(bk.createdAt).toLocaleString()}
                      </p>
                    </div>
                    <div className="flex items-center gap-1.5 shrink-0">
                      <button
                        type="button"
                        onClick={() => onRestorePreSyncBackup(bk.id)}
                        className="rounded border border-[var(--rm-border)] px-2.5 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                      >
                        Restore
                      </button>
                      <button
                        type="button"
                        onClick={() => onDeletePreSyncBackup(bk.id)}
                        className="rounded p-1 text-[var(--rm-ink-muted)] hover:text-[var(--rm-error)] cursor-pointer"
                        aria-label="Delete checkpoint"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--rm-border)] pt-4">
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={onLoadSample}
                className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                Reload Sample Family
              </button>
              <button
                type="button"
                onClick={onResetWorkspace}
                className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-error)]/40 px-3 py-1.5 text-xs font-medium text-[var(--rm-error)] hover:bg-[var(--rm-error-container)] cursor-pointer"
              >
                <Trash2 className="h-3.5 w-3.5" />
                Reset Empty
              </button>
            </div>
            <PWAInstallButton compact />
          </div>
        </section>
      )}

      {settingsQuery.trim() && !anyVisible && (
        <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-8 text-center">
          <p className="text-sm font-medium text-[var(--rm-ink)]">No matching settings found</p>
          <p className="mt-1 text-xs text-[var(--rm-ink-muted)]">
            Try searching for theme, region, rtl, forms, privacy, pin, or backup.
          </p>
        </div>
      )}
    </div>
  );
};
