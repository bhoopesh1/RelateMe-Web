/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, {useEffect, useMemo, useRef, useState} from 'react';
import {
  CalendarHeart,
  Eye,
  EyeOff,
  GitBranch,
  Home,
  Lock,
  Menu,
  Moon,
  Search,
  Settings,
  Sun,
  Wifi,
  X,
} from 'lucide-react';
import {AppLockScreen} from './components/AppLockScreen';
import {
  AddEditPersonModal,
  AddEventModal,
  AddLendingModal,
  AddMemoryModal,
  DecryptPromptModal,
  DescribeRelationModal,
  LinkRelationModal,
  MasterReviewModal,
  TreeInfoModal,
} from './components/AppModals';
import {DiscoverView} from './components/DiscoverView';
import {EventsView} from './components/EventsView';
import {HomeView} from './components/HomeView';
import {IncomingReviewSource, LanSyncQuickModal} from './components/LanWifiSyncPanel';
import {PersonProfileDrawer} from './components/PersonProfileDrawer';
import {OfflineIndicator, PWAInstallButton} from './components/PWAComponents';
import {
  ConnectionTemplateModal,
  EditRelationshipModal,
  LendingDetailModal,
  MemoryDetailModal,
  MilestoneDetailModal,
  PersonMemoryFolderModal,
} from './components/RelateMeExtraModals';
import {SettingsView} from './components/SettingsView';
import {TreesView} from './components/TreesView';
import {createEmptyStore, createSampleStore} from './data/seedData';
import {THEME_PALETTES} from './data/themes';
import {planSiblingAutoLinks, wouldCreateParentCycle} from './domain/androidHelpers';
import {parseRelativeSentence} from './domain/kinshipEngine';
import {
  decryptBackupPayload,
  encryptBackupPayload,
  generateId,
  getPinCooldownMs,
  hashPin,
  isEncryptedEnvelope,
  verifyPin,
} from './domain/security';
import {
  applySnapshotDiff,
  buildSnapshotFromStore,
  computeIntegrityWarnings,
  computeSnapshotDiff,
  downloadTextFile,
  parseSnapshotJson,
  RelateMeSnapshot,
} from './domain/syncAndBackup';
import {
  AppPreferences,
  BiologicalStatus,
  BirthOrder,
  CallingName,
  ConnectionStyleConfig,
  CustomRelationTemplate,
  EventType,
  FamilyEvent,
  FamilyMemory,
  FamilyTree,
  Gender,
  LendingRecord,
  MainTab,
  PartnershipStatus,
  Person,
  Relationship,
  RelationshipType,
  RelateMeStore,
  SpaceKind,
  SyncDiffItem,
  ThemeMode,
  ToastMessage,
} from './types/models';

const STORAGE_KEY = 'relate_me_desktop_store_v1';

function loadInitialStore(): RelateMeStore {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as RelateMeStore;
      if (parsed && Array.isArray(parsed.spaces) && parsed.spaces.length > 0 && parsed.preferences) {
        return parsed;
      }
    }
  } catch {
    // ignore corrupt storage
  }
  return createSampleStore();
}

export default function App() {
  const [store, setStore] = useState<RelateMeStore>(loadInitialStore);
  const [activeTab, setActiveTab] = useState<MainTab>(MainTab.HOME);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [isLocked, setIsLocked] = useState<boolean>(() => {
    const s = loadInitialStore();
    return Boolean(s.preferences.pinEnabled && s.preferences.pinHash);
  });

  // Drawers & modals
  const [selectedPersonId, setSelectedPersonId] = useState<string | null>(null);
  const [showAddPerson, setShowAddPerson] = useState(false);
  const [editingPerson, setEditingPerson] = useState<Person | null>(null);
  const [quickLinkDraft, setQuickLinkDraft] = useState<
    {targetId: string; role: 'CHILD_OF' | 'PARENT_OF' | 'PARTNER' | 'SIBLING'} | undefined
  >(undefined);
  const [showRenameSpace, setShowRenameSpace] = useState(false);
  const [renameSpaceDraft, setRenameSpaceDraft] = useState('');
  const [showLinkRelation, setShowLinkRelation] = useState(false);
  const [linkInitialPersonId, setLinkInitialPersonId] = useState<string | undefined>(undefined);
  const [showDescribe, setShowDescribe] = useState(false);
  const [showAddEvent, setShowAddEvent] = useState(false);
  const [editingEvent, setEditingEvent] = useState<FamilyEvent | null>(null);
  const [viewingMilestone, setViewingMilestone] = useState<{
    id: string;
    title: string;
    type: EventType;
    date: string;
    daysAway: number;
    yearsCount?: number;
    notes: string;
    source: 'EVENT' | 'DERIVED';
    rawEvent?: FamilyEvent;
  } | null>(null);
  const [showAddMemory, setShowAddMemory] = useState(false);
  const [editingMemory, setEditingMemory] = useState<FamilyMemory | null>(null);
  const [viewingMemory, setViewingMemory] = useState<FamilyMemory | null>(null);
  const [memoryDefaultPersonId, setMemoryDefaultPersonId] = useState<string | undefined>(undefined);
  const [showAddLending, setShowAddLending] = useState(false);
  const [editingLending, setEditingLending] = useState<LendingRecord | null>(null);
  const [viewingLending, setViewingLending] = useState<LendingRecord | null>(null);
  const [lendingDefaultPersonId, setLendingDefaultPersonId] = useState<string | undefined>(undefined);
  const [showTreeModal, setShowTreeModal] = useState(false);
  const [editingTree, setEditingTree] = useState<FamilyTree | null>(null);
  const [editingRelationship, setEditingRelationship] = useState<Relationship | null>(null);
  const [showTemplateModal, setShowTemplateModal] = useState(false);
  const [editingTemplate, setEditingTemplate] = useState<CustomRelationTemplate | null>(null);
  const [memoryFolderPersonId, setMemoryFolderPersonId] = useState<string | null>(null);
  const [perspectivePersonId, setPerspectivePersonId] = useState<string>('');
  const [discoverPair, setDiscoverPair] = useState<{fromId?: string; toId?: string}>({});

  // Backup / Sync state
  const [pendingEncryptedText, setPendingEncryptedText] = useState<string | null>(null);
  const [decryptError, setDecryptError] = useState('');
  const [syncDiffs, setSyncDiffs] = useState<SyncDiffItem[] | null>(null);
  const [pendingSyncSource, setPendingSyncSource] = useState<IncomingReviewSource | null>(null);
  const [isCommittingSync, setIsCommittingSync] = useState(false);
  const [showLanSyncModal, setShowLanSyncModal] = useState(false);
  const [wsConnected, setWsConnected] = useState(false);
  const [syncRefreshToken, setSyncRefreshToken] = useState(0);
  const [hasPendingIncomingWifi, setHasPendingIncomingWifi] = useState(false);

  const isRemoteSyncRef = useRef(false);
  const storeRef = useRef(store);
  storeRef.current = store;

  // Toast feedback
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const notify = (message: string, tone: ToastMessage['tone'] = 'info') => {
    const id = generateId('toast');
    setToasts((prev) => [...prev.slice(-2), {id, message, tone}]);
    window.setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 3200);
  };
  const notifyRef = useRef(notify);
  notifyRef.current = notify;

  // Persist to localStorage on state changes
  useEffect(() => {
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(store));
    } catch {
      // ignore quota issues
    }
  }, [store]);

  // Keep the local LAN sync server (port 8765) seeded with latest 10-collection snapshot
  useEffect(() => {
    if (isRemoteSyncRef.current) {
      isRemoteSyncRef.current = false;
      return;
    }
    const timer = window.setTimeout(() => {
      const snapshot = buildSnapshotFromStore(storeRef.current);
      fetch('/api/sync/seed', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({snapshot}),
      }).catch(() => {
        // Offline / static-only preview — ignore silently
      });
    }, 450);
    return () => window.clearTimeout(timer);
  }, [
    store.spaces,
    store.trees,
    store.persons,
    store.privateContacts,
    store.relationships,
    store.customTemplates,
    store.callingNames,
    store.events,
    store.memories,
    store.lendingRecords,
  ]);

  // Connect live WebSocket channel (/ws/host-sync) with exponential backoff
  useEffect(() => {
    let closed = false;
    let ws: WebSocket | null = null;
    let reconnectTimer: number | null = null;
    let attempt = 0;

    const connect = () => {
      if (closed) return;
      const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const url = `${proto}//${window.location.host}/ws/host-sync`;
      try {
        ws = new WebSocket(url);
      } catch {
        setWsConnected(false);
        return;
      }

      ws.onopen = () => {
        attempt = 0;
        setWsConnected(true);
      };

      ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(String(event.data)) as {
            event?: string;
            type?: string;
            payload?: {
              fromDeviceName?: string;
              source?: string;
              snapshot?: RelateMeSnapshot;
            };
          };
          if (msg.event === 'sync:incoming-request' || msg.type === 'sync_requested') {
            setHasPendingIncomingWifi(true);
            setSyncRefreshToken((n) => n + 1);
            notifyRef.current(
              `Incoming sync from ${msg.payload?.fromDeviceName || 'Android'} — open Wi-Fi Sync to review.`,
              'info',
            );
          } else if (msg.event === 'sync:pairing-rotated') {
            setSyncRefreshToken((n) => n + 1);
          } else if (msg.event === 'sync:committed' || msg.type === 'sync_committed') {
            setSyncRefreshToken((n) => n + 1);
            if (msg.payload?.source === 'android' && msg.payload.snapshot) {
              setHasPendingIncomingWifi(false);
              const desktopSnap = buildSnapshotFromStore(storeRef.current);
              const diffs = computeSnapshotDiff(desktopSnap, msg.payload.snapshot);
              if (diffs.length > 0) {
                isRemoteSyncRef.current = true;
                setSyncDiffs(diffs);
                setPendingSyncSource({
                  sourceLabel: `Android Update (${msg.payload.snapshot.deviceName || 'Phone'})`,
                });
                notifyRef.current(
                  `Android sent ${diffs.length} difference${diffs.length === 1 ? '' : 's'} — review in Master Review.`,
                  'info',
                );
              }
            }
          }
        } catch {
          // Ignore malformed WS message
        }
      };

      ws.onclose = () => {
        setWsConnected(false);
        if (closed) return;
        const delay = Math.min(15000, 1000 * Math.pow(1.6, attempt++));
        reconnectTimer = window.setTimeout(connect, delay);
      };

      ws.onerror = () => {
        setWsConnected(false);
      };
    };

    connect();
    return () => {
      closed = true;
      if (reconnectTimer !== null) window.clearTimeout(reconnectTimer);
      try {
        ws?.close();
      } catch {
        // Ignore close error
      }
    };
  }, []);

  // Apply Editorial Heritage palette & Light/Dark/System mode to <html>
  useEffect(() => {
    const root = document.documentElement;
    root.setAttribute('data-palette', store.preferences.palette);

    const resolveDark = () => {
      if (store.preferences.themeMode === ThemeMode.DARK) return true;
      if (store.preferences.themeMode === ThemeMode.LIGHT) return false;
      return window.matchMedia('(prefers-color-scheme: dark)').matches;
    };
    const isDark = resolveDark();
    root.classList.toggle('dark', isDark);

    const paletteMeta =
      THEME_PALETTES.find((p) => p.id === store.preferences.palette) ?? THEME_PALETTES[0];
    const themeMeta = document.querySelector('meta[name="theme-color"]');
    if (themeMeta) {
      themeMeta.setAttribute('content', isDark ? paletteMeta.themeColorDark : paletteMeta.themeColorLight);
    }

    if (store.preferences.themeMode === ThemeMode.SYSTEM) {
      const mq = window.matchMedia('(prefers-color-scheme: dark)');
      const handler = (e: MediaQueryListEvent) => root.classList.toggle('dark', e.matches);
      mq.addEventListener('change', handler);
      return () => mq.removeEventListener('change', handler);
    }
  }, [store.preferences.palette, store.preferences.themeMode]);

  // Active space & scoped collections
  const activeSpace =
    store.spaces.find((s) => s.id === store.activeSpaceId) ?? store.spaces[0];

  const scoped = useMemo(() => {
    const sid = activeSpace.id;
    return {
      trees: store.trees.filter((t) => t.spaceId === sid),
      persons: store.persons.filter((p) => p.spaceId === sid),
      contacts: store.privateContacts.filter((c) => c.spaceId === sid),
      relationships: store.relationships.filter((r) => r.spaceId === sid),
      customTemplates: store.customTemplates.filter((t) => t.spaceId === sid),
      callingNames: store.callingNames.filter((c) => c.spaceId === sid),
      events: store.events.filter((e) => e.spaceId === sid),
      memories: store.memories.filter((m) => m.spaceId === sid),
      lending: store.lendingRecords.filter((l) => l.spaceId === sid),
    };
  }, [store, activeSpace.id]);

  const selectedPerson = scoped.persons.find((p) => p.id === selectedPersonId) ?? null;
  const selfPerson =
    scoped.persons.find((p) => p.id === activeSpace.selfPersonId) ?? scoped.persons[0] ?? null;
  const activePerspectiveId = scoped.persons.some((p) => p.id === perspectivePersonId)
    ? perspectivePersonId
    : selfPerson?.id || '';

  // Preference mutators
  const updatePrefs = (patch: Partial<AppPreferences>) => {
    setStore((prev) => ({
      ...prev,
      preferences: {...prev.preferences, ...patch},
    }));
  };

  const updateConnectionStyles = (next: ConnectionStyleConfig) => {
    updatePrefs({connectionStyles: next});
  };

  // Space & Tree handlers
  const handleSwitchSpace = (spaceId: string) => {
    const nextTree = store.trees.find((t) => t.spaceId === spaceId);
    setStore((prev) => ({
      ...prev,
      activeSpaceId: spaceId,
      activeTreeId: nextTree?.id || '',
    }));
    setPerspectivePersonId('');
    setSelectedPersonId(null);
    notify('Switched active space.');
  };

  const handleCreateSpace = (name: string, kind: SpaceKind) => {
    const now = new Date().toISOString();
    const spaceId = generateId(kind === SpaceKind.ALTERNATE ? 'space_alt' : 'space_fam');
    const treeId = generateId('tree');
    setStore((prev) => ({
      ...prev,
      spaces: [
        ...prev.spaces,
        {id: spaceId, spaceName: name, kind, selfPersonId: '', createdAt: now, updatedAt: now},
      ],
      trees: [
        ...prev.trees,
        {
          id: treeId,
          spaceId,
          treeName: `${name} Tree`,
          description: '',
          branchCategory: kind === SpaceKind.ALTERNATE ? 'ALTERNATE' : 'FAMILY',
          referencePersonId: '',
          personIds: [],
          archived: false,
          updatedAt: now,
        },
      ],
      activeSpaceId: spaceId,
      activeTreeId: treeId,
    }));
    setPerspectivePersonId('');
    notify(`Created "${name}".`, 'success');
  };

  const handleCreateFriendsSpace = () => {
    const existingAlt = store.spaces.find((s) => s.kind === SpaceKind.ALTERNATE);
    if (existingAlt) {
      handleSwitchSpace(existingAlt.id);
      return;
    }
    handleCreateSpace('Friends & Mentors', SpaceKind.ALTERNATE);
  };

  const handleUpdateSpaceSelf = (spaceId: string, selfPersonId: string) => {
    setStore((prev) => ({
      ...prev,
      spaces: prev.spaces.map((s) =>
        s.id === spaceId ? {...s, selfPersonId, updatedAt: new Date().toISOString()} : s,
      ),
    }));
    setPerspectivePersonId(selfPersonId);
    notify('Updated reference person.', 'success');
  };

  const handleSaveTree = (
    data: {treeName: string; description: string; branchCategory: string; parentTreeId?: string},
    existingId?: string,
  ) => {
    const now = new Date().toISOString();
    if (existingId) {
      setStore((prev) => ({
        ...prev,
        trees: prev.trees.map((t) =>
          t.id === existingId
            ? {
                ...t,
                treeName: data.treeName,
                description: data.description,
                branchCategory: data.branchCategory,
                parentTreeId: data.parentTreeId || '',
                updatedAt: now,
              }
            : t,
        ),
      }));
      notify('Tree details updated.', 'success');
    } else {
      const treeId = generateId('tree');
      setStore((prev) => ({
        ...prev,
        trees: [
          ...prev.trees,
          {
            id: treeId,
            spaceId: activeSpace.id,
            treeName: data.treeName,
            description: data.description,
            branchCategory: data.branchCategory,
            parentTreeId: data.parentTreeId || '',
            referencePersonId: activePerspectiveId,
            personIds: activePerspectiveId ? [activePerspectiveId] : [],
            archived: false,
            updatedAt: now,
          },
        ],
        activeTreeId: treeId,
      }));
      notify(`Created tree "${data.treeName}".`, 'success');
    }
    setShowTreeModal(false);
    setEditingTree(null);
  };

  const handleToggleArchiveTree = (treeId: string) => {
    setStore((prev) => ({
      ...prev,
      trees: prev.trees.map((t) =>
        t.id === treeId ? {...t, archived: !t.archived, updatedAt: new Date().toISOString()} : t,
      ),
    }));
    notify('Updated tree archive status.');
  };

  const handleDeleteTree = (treeId: string) => {
    setStore((prev) => {
      const remaining = prev.trees.filter((t) => t.id !== treeId);
      const nextActive =
        prev.activeTreeId === treeId
          ? remaining.find((t) => t.spaceId === prev.activeSpaceId)?.id || ''
          : prev.activeTreeId;
      return {...prev, trees: remaining, activeTreeId: nextActive};
    });
    notify('Tree removed.');
  };

  const handleAddExistingToTree = (treeId: string, personId: string) => {
    setStore((prev) => ({
      ...prev,
      trees: prev.trees.map((t) =>
        t.id === treeId && !t.personIds.includes(personId)
          ? {...t, personIds: [...t.personIds, personId], updatedAt: new Date().toISOString()}
          : t,
      ),
    }));
    notify('Added relative to tree.', 'success');
  };

  const handleMergeTrees = (sourceTreeId: string, targetTreeId: string) => {
    if (sourceTreeId === targetTreeId) return;
    setStore((prev) => {
      const source = prev.trees.find((t) => t.id === sourceTreeId);
      if (!source) return prev;
      return {
        ...prev,
        trees: prev.trees.map((t) => {
          if (t.id === targetTreeId) {
            const merged = Array.from(new Set([...t.personIds, ...source.personIds]));
            return {...t, personIds: merged, updatedAt: new Date().toISOString()};
          }
          return t;
        }),
        activeTreeId: targetTreeId,
      };
    });
    notify('Merged trees together.', 'success');
  };

  const handleConnectMarriage = (partnerAId: string, partnerBId: string, notes: string) => {
    const now = new Date().toISOString();
    setStore((prev) => ({
      ...prev,
      relationships: [
        ...prev.relationships,
        {
          id: generateId('rel'),
          spaceId: activeSpace.id,
          personAId: partnerAId,
          personBId: partnerBId,
          type: RelationshipType.PARTNERSHIP,
          biologicalStatus: BiologicalStatus.LEGAL,
          partnershipStatus: PartnershipStatus.MARRIED,
          startDate: '',
          endDate: '',
          customForwardLabel: '',
          customInverseLabel: '',
          symmetric: true,
          customCategory: '',
          notes: notes.trim(),
          updatedAt: now,
        },
      ],
    }));
    notify('Connected branches via marriage.', 'success');
  };

  // Person handlers
  const handleSavePerson = (
    personData: Omit<Person, 'id' | 'spaceId' | 'updatedAt'>,
    contactData: {phone: string; email: string; privateNotes: string},
    existingId?: string,
    quickLink?: {targetId: string; type: RelationshipType; aIsParent: boolean},
  ) => {
    const now = new Date().toISOString();
    const personId = existingId || generateId('p');
    const sid = activeSpace.id;

    setStore((prev) => {
      const nextPersons = existingId
        ? prev.persons.map((p) => (p.id === existingId ? {...p, ...personData, updatedAt: now} : p))
        : [...prev.persons, {...personData, id: personId, spaceId: sid, updatedAt: now}];

      const hasContact = contactData.phone || contactData.email || contactData.privateNotes;
      const otherContacts = prev.privateContacts.filter((c) => c.personId !== personId);
      const nextContacts = hasContact
        ? [...otherContacts, {personId, spaceId: sid, ...contactData, updatedAt: now}]
        : otherContacts;

      const nextRels = [...prev.relationships];
      if (!existingId && quickLink?.targetId) {
        nextRels.push({
          id: generateId('rel'),
          spaceId: sid,
          personAId: quickLink.aIsParent ? personId : quickLink.targetId,
          personBId: quickLink.aIsParent ? quickLink.targetId : personId,
          type: quickLink.type,
          biologicalStatus: BiologicalStatus.BIOLOGICAL,
          partnershipStatus:
            quickLink.type === RelationshipType.PARTNERSHIP
              ? PartnershipStatus.MARRIED
              : PartnershipStatus.NONE,
          startDate: '',
          endDate: '',
          customForwardLabel: '',
          customInverseLabel: '',
          symmetric:
            quickLink.type === RelationshipType.PARTNERSHIP ||
            quickLink.type === RelationshipType.SIBLING_FALLBACK,
          customCategory: '',
          notes: '',
          updatedAt: now,
        });

        // Auto-link non-STEP parents when adding a sibling (matching SiblingAutoLinkPlanner.kt)
        if (quickLink.type === RelationshipType.SIBLING_FALLBACK) {
          const autoParentLinks = planSiblingAutoLinks(personId, quickLink.targetId, prev.relationships);
          for (const plan of autoParentLinks) {
            nextRels.push({
              id: generateId('rel'),
              spaceId: sid,
              personAId: plan.parentId,
              personBId: plan.childId,
              type: RelationshipType.PARENT_CHILD,
              biologicalStatus: plan.biologicalStatus,
              partnershipStatus: PartnershipStatus.NONE,
              startDate: '',
              endDate: '',
              customForwardLabel: '',
              customInverseLabel: '',
              symmetric: false,
              customCategory: '',
              notes: '',
              updatedAt: now,
            });
          }
        }
      }

      const nextTrees = prev.trees.map((t) =>
        t.id === prev.activeTreeId && !t.personIds.includes(personId)
          ? {...t, personIds: [...t.personIds, personId], updatedAt: now}
          : t,
      );

      const nextSpaces = prev.spaces.map((s) =>
        s.id === sid && !s.selfPersonId ? {...s, selfPersonId: personId} : s,
      );

      return {
        ...prev,
        spaces: nextSpaces,
        trees: nextTrees,
        persons: nextPersons,
        privateContacts: nextContacts,
        relationships: nextRels,
      };
    });

    setShowAddPerson(false);
    setEditingPerson(null);
    setQuickLinkDraft(undefined);
    notify(existingId ? 'Profile updated.' : `Added ${personData.fullName}.`, 'success');
  };

  const handleToggleFavorite = (personId: string) => {
    setStore((prev) => ({
      ...prev,
      persons: prev.persons.map((p) =>
        p.id === personId ? {...p, isFavorite: !p.isFavorite, updatedAt: new Date().toISOString()} : p,
      ),
    }));
  };

  const handleUpdatePhoto = (personId: string, dataUrl: string) => {
    setStore((prev) => ({
      ...prev,
      persons: prev.persons.map((p) =>
        p.id === personId ? {...p, photoUri: dataUrl, updatedAt: new Date().toISOString()} : p,
      ),
    }));
    notify(dataUrl ? 'Photo updated.' : 'Photo removed.', 'success');
  };

  const handleUpdateBirthOrder = (personId: string, birthOrder: BirthOrder) => {
    setStore((prev) => ({
      ...prev,
      persons: prev.persons.map((p) =>
        p.id === personId ? {...p, birthOrder, updatedAt: new Date().toISOString()} : p,
      ),
    }));
    notify('Child order updated.');
  };

  const handleDeletePerson = (personId: string) => {
    setStore((prev) => ({
      ...prev,
      persons: prev.persons.filter((p) => p.id !== personId),
      privateContacts: prev.privateContacts.filter((c) => c.personId !== personId),
      relationships: prev.relationships.filter((r) => r.personAId !== personId && r.personBId !== personId),
      trees: prev.trees.map((t) => ({...t, personIds: t.personIds.filter((id) => id !== personId)})),
      lendingRecords: prev.lendingRecords.filter((l) => l.personId !== personId),
      spaces: prev.spaces.map((s) => (s.selfPersonId === personId ? {...s, selfPersonId: ''} : s)),
    }));
    setSelectedPersonId(null);
    notify('Person removed from space.');
  };

  // Relationship handlers
  const handleCreateRelation = (rel: Omit<Relationship, 'id' | 'spaceId' | 'updatedAt'>) => {
    if (
      rel.type === RelationshipType.PARENT_CHILD &&
      wouldCreateParentCycle(rel.personAId, rel.personBId, scoped.relationships)
    ) {
      notify('Cannot create this parent-child link because it would create an ancestor cycle.', 'warning');
      return;
    }
    const newRel: Relationship = {
      ...rel,
      id: generateId('rel'),
      spaceId: activeSpace.id,
      updatedAt: new Date().toISOString(),
    };
    setStore((prev) => ({...prev, relationships: [...prev.relationships, newRel]}));
    setShowLinkRelation(false);
    setLinkInitialPersonId(undefined);
    notify('Relationship linked.', 'success');
  };

  const handleDeleteRelationship = (relId: string) => {
    setStore((prev) => ({
      ...prev,
      relationships: prev.relationships.filter((r) => r.id !== relId),
    }));
    notify('Relationship removed.');
  };

  const handleSaveCallingName = (entry: Omit<CallingName, 'id' | 'spaceId' | 'updatedAt'>) => {
    const now = new Date().toISOString();
    setStore((prev) => ({
      ...prev,
      callingNames: [
        ...prev.callingNames,
        {...entry, id: generateId('cn'), spaceId: activeSpace.id, updatedAt: now},
      ],
    }));
    notify('Saved household calling term.', 'success');
  };

  const handleDeleteCallingName = (id: string) => {
    setStore((prev) => ({
      ...prev,
      callingNames: prev.callingNames.filter((c) => c.id !== id),
    }));
    notify('Calling term removed.');
  };

  // Guided NL Relative commit
  const handleCommitDescribed = (
    relativeName: string,
    parsed: ReturnType<typeof parseRelativeSentence>,
  ) => {
    const now = new Date().toISOString();
    const sid = activeSpace.id;
    let prevAnchorId = selfPerson?.id;

    if (!prevAnchorId) {
      notify('Add yourself first before linking a described relative.', 'warning');
      return;
    }

    const newPersons: Person[] = [];
    const newRels: Relationship[] = [];

    parsed.steps.forEach((step, idx) => {
      const isLast = idx === parsed.steps.length - 1;
      const newId = generateId('p');
      newPersons.push({
        id: newId,
        spaceId: sid,
        fullName: isLast ? relativeName : `${step.label} (link)`,
        nickname: isLast ? relativeName.split(' ')[0] : step.label,
        gender: step.gender || Gender.UNKNOWN,
        birthDate: '',
        deathDate: '',
        birthOrder: step.birthOrder || BirthOrder.UNKNOWN,
        living: true,
        photoUri: '',
        city: '',
        state: '',
        country: '',
        occupation: '',
        languagesSpoken: [store.preferences.primaryLanguage],
        notes: isLast ? `Added via: "${parsed.cleaned}"` : 'Intermediate link node',
        updatedAt: now,
      });

      newRels.push({
        id: generateId('rel'),
        spaceId: sid,
        personAId: step.aIsParent ? prevAnchorId! : newId,
        personBId: step.aIsParent ? newId : prevAnchorId!,
        type: step.type,
        biologicalStatus:
          step.type === RelationshipType.CUSTOM ? BiologicalStatus.SOCIAL : BiologicalStatus.BIOLOGICAL,
        partnershipStatus:
          step.type === RelationshipType.PARTNERSHIP ? PartnershipStatus.MARRIED : PartnershipStatus.NONE,
        startDate: '',
        endDate: '',
        customForwardLabel: step.type === RelationshipType.CUSTOM ? step.label : '',
        customInverseLabel: step.type === RelationshipType.CUSTOM ? step.label : '',
        symmetric: step.type !== RelationshipType.PARENT_CHILD && step.type !== RelationshipType.GUARDIANSHIP,
        customCategory: '',
        notes: '',
        updatedAt: now,
      });

      prevAnchorId = newId;
    });

    setStore((prev) => ({
      ...prev,
      persons: [...prev.persons, ...newPersons],
      relationships: [...prev.relationships, ...newRels],
      trees: prev.trees.map((t) =>
        t.id === prev.activeTreeId
          ? {...t, personIds: [...t.personIds, ...newPersons.map((p) => p.id)], updatedAt: now}
          : t,
      ),
    }));
    setShowDescribe(false);
    notify(`Added ${relativeName} via ${parsed.steps.length}-step chain.`, 'success');
  };

  // Events, Memories, Lending handlers
  const handleSaveEvent = (
    ev: Omit<FamilyEvent, 'id' | 'spaceId' | 'updatedAt'>,
    existingId?: string,
  ) => {
    const now = new Date().toISOString();
    setStore((prev) => ({
      ...prev,
      events: existingId
        ? prev.events.map((e) => (e.id === existingId ? {...e, ...ev, updatedAt: now} : e))
        : [...prev.events, {...ev, id: generateId('ev'), spaceId: activeSpace.id, updatedAt: now}],
    }));
    setShowAddEvent(false);
    setEditingEvent(null);
    notify(existingId ? 'Milestone updated.' : 'Milestone event added.', 'success');
  };

  const handleDeleteEvent = (id: string) => {
    setStore((prev) => ({...prev, events: prev.events.filter((e) => e.id !== id)}));
    notify('Event deleted.');
  };

  const handleSaveMemory = (
    mem: Omit<FamilyMemory, 'id' | 'spaceId' | 'updatedAt'>,
    existingId?: string,
  ) => {
    const now = new Date().toISOString();
    setStore((prev) => ({
      ...prev,
      memories: existingId
        ? prev.memories.map((m) => (m.id === existingId ? {...m, ...mem, updatedAt: now} : m))
        : [...prev.memories, {...mem, id: generateId('mem'), spaceId: activeSpace.id, updatedAt: now}],
    }));
    setShowAddMemory(false);
    setEditingMemory(null);
    notify(existingId ? 'Memory updated.' : 'Memory saved to folder.', 'success');
  };

  const handleDeleteMemory = (id: string) => {
    setStore((prev) => ({...prev, memories: prev.memories.filter((m) => m.id !== id)}));
    notify('Memory removed.');
  };

  const handleSaveLending = (
    rec: Omit<LendingRecord, 'id' | 'spaceId' | 'updatedAt'>,
    existingId?: string,
  ) => {
    const now = new Date().toISOString();
    setStore((prev) => ({
      ...prev,
      lendingRecords: existingId
        ? prev.lendingRecords.map((l) => (l.id === existingId ? {...l, ...rec, updatedAt: now} : l))
        : [
            ...prev.lendingRecords,
            {...rec, id: generateId('lend'), spaceId: activeSpace.id, updatedAt: now},
          ],
    }));
    setShowAddLending(false);
    setEditingLending(null);
    notify(existingId ? 'Lending record updated.' : 'Lending record added.', 'success');
  };

  const handleToggleLendingSettled = (id: string) => {
    const today = new Date().toISOString().slice(0, 10);
    setStore((prev) => ({
      ...prev,
      lendingRecords: prev.lendingRecords.map((l) =>
        l.id === id
          ? {...l, settled: !l.settled, settledDate: !l.settled ? today : '', updatedAt: new Date().toISOString()}
          : l,
      ),
    }));
  };

  const handleDeleteLending = (id: string) => {
    setStore((prev) => ({...prev, lendingRecords: prev.lendingRecords.filter((l) => l.id !== id)}));
    notify('Lending record deleted.');
  };

  // Security & PIN Lock handlers
  const handleSetPin = async (pin: string) => {
    const digest = await hashPin(pin);
    updatePrefs({pinHash: digest, pinEnabled: true, pinFailedAttempts: 0, pinLockedUntil: 0});
    notify('App PIN lock updated.', 'success');
  };

  const handleDisablePin = () => {
    updatePrefs({pinHash: '', pinEnabled: false, pinFailedAttempts: 0, pinLockedUntil: 0});
    setIsLocked(false);
    notify('App PIN lock disabled.');
  };

  const handleAttemptUnlock = async (pin: string): Promise<boolean> => {
    const ok = await verifyPin(pin, store.preferences.pinHash);
    if (ok) {
      updatePrefs({pinFailedAttempts: 0, pinLockedUntil: 0});
      setIsLocked(false);
      return true;
    }
    const attempts = store.preferences.pinFailedAttempts + 1;
    const cooldown = getPinCooldownMs(attempts);
    updatePrefs({
      pinFailedAttempts: attempts,
      pinLockedUntil: cooldown > 0 ? Date.now() + cooldown : 0,
    });
    return false;
  };

  // Backup & Sync Snapshot handlers
  const handleExportPlain = () => {
    const snap = buildSnapshotFromStore(store);
    downloadTextFile(`relate-me-snapshot-${new Date().toISOString().slice(0, 10)}.json`, JSON.stringify(snap, null, 2));
    notify('Exported LanSyncSnapshot JSON.', 'success');
  };

  const handleExportEncrypted = async (passphrase: string) => {
    const snap = buildSnapshotFromStore(store);
    const sealed = await encryptBackupPayload(JSON.stringify(snap), passphrase);
    downloadTextFile(`relate-me-encrypted-${new Date().toISOString().slice(0, 10)}.json`, sealed);
    notify('Exported AES-256-GCM encrypted backup.', 'success');
  };

  const handleOpenWifiReview = (snapshot: RelateMeSnapshot, source: IncomingReviewSource) => {
    try {
      const desktop = buildSnapshotFromStore(storeRef.current);
      const diffs = computeSnapshotDiff(desktop, snapshot);
      if (diffs.length === 0) {
        notify('Devices are already in sync — no differences found.', 'success');
        setHasPendingIncomingWifi(false);
        fetch('/api/sync/pending', {method: 'DELETE'}).catch(() => {});
        setSyncRefreshToken((n) => n + 1);
        return;
      }
      setPendingSyncSource(source);
      setSyncDiffs(diffs);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Unable to compare snapshots.', 'error');
    }
  };

  const processSnapshotText = (rawText: string) => {
    try {
      const incoming = parseSnapshotJson(rawText);
      const desktop = buildSnapshotFromStore(store);
      const diffs = computeSnapshotDiff(desktop, incoming);
      if (diffs.length === 0) {
        notify('Snapshot matches your local archive—no changes needed.', 'info');
      } else {
        setPendingSyncSource({sourceLabel: 'Backup File'});
        setSyncDiffs(diffs);
      }
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Invalid backup file.', 'error');
    }
  };

  const handleImportText = (rawText: string) => {
    if (isEncryptedEnvelope(rawText)) {
      setDecryptError('');
      setPendingEncryptedText(rawText);
      return;
    }
    processSnapshotText(rawText);
  };

  const handleDecryptAndReview = async (passphrase: string) => {
    if (!pendingEncryptedText) return;
    try {
      const plain = await decryptBackupPayload(pendingEncryptedText, passphrase);
      setPendingEncryptedText(null);
      setDecryptError('');
      processSnapshotText(plain);
    } catch {
      setDecryptError('Wrong passphrase or tampered backup envelope.');
    }
  };

  const handleRenameSpace = (spaceId: string, newName: string) => {
    setStore((prev) => ({
      ...prev,
      spaces: prev.spaces.map((s) =>
        s.id === spaceId ? {...s, spaceName: newName, updatedAt: new Date().toISOString()} : s,
      ),
    }));
    notify(`Renamed space to "${newName}".`, 'success');
  };

  const handleDeleteSpace = (spaceId: string) => {
    setStore((prev) => {
      if (prev.spaces.length <= 1) return prev;
      const nextSpaces = prev.spaces.filter((s) => s.id !== spaceId);
      const nextActiveSpaceId =
        prev.activeSpaceId === spaceId ? nextSpaces[0].id : prev.activeSpaceId;
      const nextTrees = prev.trees.filter((t) => t.spaceId !== spaceId);
      const nextActiveTreeId =
        nextTrees.find((t) => t.spaceId === nextActiveSpaceId)?.id || '';
      return {
        ...prev,
        spaces: nextSpaces,
        trees: nextTrees,
        persons: prev.persons.filter((p) => p.spaceId !== spaceId),
        privateContacts: prev.privateContacts.filter((c) => c.spaceId !== spaceId),
        relationships: prev.relationships.filter((r) => r.spaceId !== spaceId),
        customTemplates: prev.customTemplates.filter((t) => t.spaceId !== spaceId),
        callingNames: prev.callingNames.filter((c) => c.spaceId !== spaceId),
        events: prev.events.filter((e) => e.spaceId !== spaceId),
        memories: prev.memories.filter((m) => m.spaceId !== spaceId),
        lendingRecords: prev.lendingRecords.filter((l) => l.spaceId !== spaceId),
        activeSpaceId: nextActiveSpaceId,
        activeTreeId: nextActiveTreeId,
      };
    });
    setPerspectivePersonId('');
    setSelectedPersonId(null);
    notify('Space deleted.');
  };

  const handleUpdateRelationship = (updated: Relationship) => {
    if (
      updated.type === RelationshipType.PARENT_CHILD &&
      wouldCreateParentCycle(updated.personAId, updated.personBId, scoped.relationships, updated.id)
    ) {
      notify('Cannot save this parent-child link because it would create an ancestor cycle.', 'warning');
      return;
    }
    setStore((prev) => ({
      ...prev,
      relationships: prev.relationships.map((r) => (r.id === updated.id ? updated : r)),
    }));
    setEditingRelationship(null);
    notify('Relationship updated.', 'success');
  };

  const handleSaveTemplate = (
    tpl: Omit<CustomRelationTemplate, 'id' | 'spaceId' | 'updatedAt'>,
    existingId?: string,
  ) => {
    const now = new Date().toISOString();
    setStore((prev) => ({
      ...prev,
      customTemplates: existingId
        ? prev.customTemplates.map((t) =>
            t.id === existingId ? {...t, ...tpl, updatedAt: now} : t,
          )
        : [
            ...prev.customTemplates,
            {...tpl, id: generateId('tpl'), spaceId: activeSpace.id, updatedAt: now},
          ],
    }));
    setShowTemplateModal(false);
    setEditingTemplate(null);
    notify(existingId ? 'Connection form updated.' : 'Connection form created.', 'success');
  };

  const handleDeleteTemplate = (tplId: string) => {
    setStore((prev) => ({
      ...prev,
      customTemplates: prev.customTemplates.filter((t) => t.id !== tplId),
    }));
    notify('Connection form removed.');
  };

  const makePreSyncBackupEntry = (currentStore: RelateMeStore, label: string) => {
    const snap = buildSnapshotFromStore(currentStore);
    return {
      id: generateId('bk'),
      createdAt: new Date().toISOString(),
      label,
      snapshotJson: JSON.stringify(snap),
    };
  };

  const handleSavePreSyncBackup = (label: string) => {
    setStore((prev) => {
      const entry = makePreSyncBackupEntry(prev, label);
      return {
        ...prev,
        preSyncBackups: [entry, ...(prev.preSyncBackups || [])].slice(0, 10),
      };
    });
    notify('Saved local checkpoint.', 'success');
  };

  const handleRestorePreSyncBackup = (backupId: string) => {
    const bk = (store.preSyncBackups || []).find((b) => b.id === backupId);
    if (!bk) return;
    processSnapshotText(bk.snapshotJson);
  };

  const handleDeletePreSyncBackup = (backupId: string) => {
    setStore((prev) => ({
      ...prev,
      preSyncBackups: (prev.preSyncBackups || []).filter((b) => b.id !== backupId),
    }));
    notify('Checkpoint deleted.');
  };

  const handleCommitSync = async () => {
    if (!syncDiffs || isCommittingSync) return;
    setIsCommittingSync(true);
    const activeDiffs = syncDiffs;
    const source = pendingSyncSource;
    const current = storeRef.current;
    const checkpoint = makePreSyncBackupEntry(
      current,
      `Auto backup before sync (${activeDiffs.length} changes)`,
    );
    const merged = applySnapshotDiff(current, activeDiffs);
    const nextStore: RelateMeStore = {
      ...merged,
      preSyncBackups: [checkpoint, ...(current.preSyncBackups || [])].slice(0, 10),
    };

    isRemoteSyncRef.current = true;
    setStore(nextStore);

    let pushNote = '';
    let tone: ToastMessage['tone'] = 'success';
    try {
      const snapshot = buildSnapshotFromStore(nextStore);
      const res = await fetch('/api/sync/commit', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({
          snapshot,
          label: source?.phoneUrl ? 'pre-wifi-sync' : 'pre-backup-sync',
          phoneUrl: source?.phoneUrl,
          pairingKey: source?.pairingKey,
        }),
      });
      if (res.ok) {
        const result = (await res.json()) as {
          pushedToPhone?: boolean;
          phonePushError?: string | null;
        };
        if (source?.phoneUrl) {
          if (result.pushedToPhone) {
            pushNote = ' Synced back to Android.';
          } else if (result.phonePushError) {
            pushNote = ` (${result.phonePushError})`;
            tone = 'warning';
          }
        }
      }
    } catch {
      if (source?.phoneUrl) {
        pushNote = ' (Saved locally; could not push back to phone.)';
        tone = 'warning';
      }
    } finally {
      setIsCommittingSync(false);
    }

    const count = activeDiffs.length;
    setSyncDiffs(null);
    setPendingSyncSource(null);
    setHasPendingIncomingWifi(false);
    setSyncRefreshToken((n) => n + 1);
    notify(`Committed ${count} reviewed change${count === 1 ? '' : 's'}.${pushNote}`, tone);
  };

  // App Lock Gate
  if (isLocked && store.preferences.pinEnabled && store.preferences.pinHash) {
    return (
      <AppLockScreen
        lockedUntil={store.preferences.pinLockedUntil}
        failedAttempts={store.preferences.pinFailedAttempts}
        onUnlock={handleAttemptUnlock}
        onEmergencyReset={() => {
          const fresh = createEmptyStore();
          setStore(fresh);
          setIsLocked(false);
          notify('Local vault reset.', 'warning');
        }}
      />
    );
  }

  const navItems: {id: MainTab; label: string; icon: React.ComponentType<{className?: string}>}[] = [
    {id: MainTab.HOME, label: 'Home', icon: Home},
    {id: MainTab.TREES, label: 'Trees', icon: GitBranch},
    {id: MainTab.DISCOVER, label: 'Discover', icon: Search},
    {id: MainTab.EVENTS, label: 'Events', icon: CalendarHeart},
    {id: MainTab.SETTINGS, label: 'Settings', icon: Settings},
  ];

  const isDarkActive =
    store.preferences.themeMode === ThemeMode.DARK ||
    (store.preferences.themeMode === ThemeMode.SYSTEM &&
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-color-scheme: dark)').matches);

  const sidebarContent = (
    <div className="flex h-full flex-col justify-between bg-[var(--rm-surface)]">
      <div className="space-y-6 p-4">
        {/* Brand Wordmark */}
        <div className="flex items-center justify-between px-2 pt-1">
          <div className="flex items-center gap-2.5">
            <img src="/icon.svg" alt="" className="h-7 w-7 rounded-lg" />
            <span className="font-display text-xl font-bold tracking-tight text-[var(--rm-ink)] whitespace-nowrap">
              Relate-Me
            </span>
          </div>
          <button
            type="button"
            onClick={() => setMobileNavOpen(false)}
            className="rounded p-1 text-[var(--rm-ink-muted)] lg:hidden cursor-pointer"
            aria-label="Close navigation"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Space Switcher */}
        <div className="px-1">
          <label className="mb-1 block text-[11px] font-medium text-[var(--rm-ink-muted)]">
            Active Space
          </label>
          <select
            value={activeSpace.id}
            onChange={(e) => handleSwitchSpace(e.target.value)}
            className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2.5 py-2 text-xs font-medium text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
          >
            {store.spaces.map((s) => (
              <option key={s.id} value={s.id}>
                {s.spaceName}
              </option>
            ))}
          </select>
        </div>

        {/* 5 Core Navigation Tabs */}
        <nav className="space-y-1">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => {
                  setActiveTab(item.id);
                  setMobileNavOpen(false);
                }}
                className={`flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition whitespace-nowrap cursor-pointer ${
                  active
                    ? 'bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
                    : 'text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)]'
                }`}
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>
      </div>

      {/* Sidebar Footer: Quick Controls & PWA Install */}
      <div className="space-y-2.5 border-t border-[var(--rm-border)] p-4">
        <div className="flex items-center justify-between gap-1">
          <button
            type="button"
            onClick={() =>
              updatePrefs({themeMode: isDarkActive ? ThemeMode.LIGHT : ThemeMode.DARK})
            }
            className="flex flex-1 items-center justify-center gap-1.5 rounded-lg border border-[var(--rm-border)] py-1.5 text-xs font-medium text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
            title="Toggle light/dark mode"
          >
            {isDarkActive ? <Sun className="h-3.5 w-3.5" /> : <Moon className="h-3.5 w-3.5" />}
            <span>{isDarkActive ? 'Light' : 'Dark'}</span>
          </button>
          <button
            type="button"
            onClick={() =>
              updatePrefs({screenPrivacyEnabled: !store.preferences.screenPrivacyEnabled})
            }
            className={`rounded-lg border p-1.5 cursor-pointer ${
              store.preferences.screenPrivacyEnabled
                ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)]'
            }`}
            title="Toggle privacy blur"
          >
            {store.preferences.screenPrivacyEnabled ? (
              <EyeOff className="h-3.5 w-3.5" />
            ) : (
              <Eye className="h-3.5 w-3.5" />
            )}
          </button>
          {store.preferences.pinEnabled && (
            <button
              type="button"
              onClick={() => setIsLocked(true)}
              className="rounded-lg border border-[var(--rm-border)] p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
              title="Lock app"
            >
              <Lock className="h-3.5 w-3.5" />
            </button>
          )}
        </div>
        <button
          type="button"
          onClick={() => {
            setMobileNavOpen(false);
            setShowLanSyncModal(true);
          }}
          className="relative flex w-full items-center justify-center gap-2 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/60 py-2 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
        >
          <Wifi className="h-3.5 w-3.5 text-[var(--rm-primary)]" />
          <span>Wi-Fi Sync</span>
          {hasPendingIncomingWifi && (
            <span
              className="h-2 w-2 rounded-full bg-[var(--rm-primary)]"
              aria-label="Incoming Android sync ready"
            />
          )}
        </button>
        <PWAInstallButton />
      </div>
    </div>
  );

  return (
    <div className="flex h-screen overflow-hidden bg-[var(--rm-bg)] text-[var(--rm-ink)]">
      {/* Desktop Sidebar (240px) */}
      <aside className="hidden w-60 shrink-0 border-r border-[var(--rm-border)] lg:block">
        {sidebarContent}
      </aside>

      {/* Mobile Slide-Over Sidebar */}
      {mobileNavOpen && (
        <div
          className="fixed inset-0 z-50 flex bg-black/45 lg:hidden"
          onClick={() => setMobileNavOpen(false)}
        >
          <aside
            className="h-full w-64 border-r border-[var(--rm-border)] shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            {sidebarContent}
          </aside>
        </div>
      )}

      {/* Main Content Shell */}
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
        {/* Top Bar (Clean desktop breadcrumb bar / mobile hamburger) */}
        <header className="flex h-14 shrink-0 items-center justify-between gap-4 border-b border-[var(--rm-border)] bg-[var(--rm-surface)] px-4 lg:px-8">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileNavOpen(true)}
              className="rounded-md p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] lg:hidden cursor-pointer"
              aria-label="Open menu"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="flex items-center gap-2 text-xs text-[var(--rm-ink-muted)] truncate">
              <span className="truncate font-medium text-[var(--rm-ink)]">{activeSpace.spaceName}</span>
              <span aria-hidden="true">/</span>
              <span className="capitalize">
                {navItems.find((n) => n.id === activeTab)?.label}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-3 shrink-0">
            <span className="hidden text-xs text-[var(--rm-ink-muted)] sm:inline tabular-nums">
              {scoped.persons.length} people · {scoped.relationships.length} links
            </span>
          </div>
        </header>

        {/* Scrollable Active View */}
        <main
          dir={store.preferences.rtlPreviewEnabled ? 'rtl' : 'ltr'}
          className="flex-1 overflow-y-auto px-4 py-6 lg:px-8"
        >
          {activeTab === MainTab.HOME && (
            <HomeView
              spaces={store.spaces}
              activeSpace={activeSpace}
              perspectivePersonId={activePerspectiveId}
              onChangePerspective={(pid) => {
                setPerspectivePersonId(pid);
                notify('Switched perspective.', 'info');
              }}
              onSwitchSpace={handleSwitchSpace}
              onCreateFriendsSpace={handleCreateFriendsSpace}
              onRenameSpace={() => {
                setRenameSpaceDraft(activeSpace.spaceName);
                setShowRenameSpace(true);
              }}
              onTogglePrivacy={() =>
                updatePrefs({screenPrivacyEnabled: !store.preferences.screenPrivacyEnabled})
              }
              trees={scoped.trees}
              onOpenTree={(treeId) => {
                setStore((prev) => ({...prev, activeTreeId: treeId}));
                setActiveTab(MainTab.TREES);
              }}
              onEditTree={(tree) => {
                setEditingTree(tree);
                setShowTreeModal(true);
              }}
              onNewTree={() => {
                setEditingTree(null);
                setShowTreeModal(true);
              }}
              persons={scoped.persons}
              relationships={scoped.relationships}
              events={scoped.events}
              memories={scoped.memories}
              lendingRecords={scoped.lending}
              dateFormat={store.preferences.dateFormat}
              privacyBlur={store.preferences.screenPrivacyEnabled}
              onNavigate={setActiveTab}
              onOpenPerson={setSelectedPersonId}
              onAddPerson={() => {
                setEditingPerson(null);
                setQuickLinkDraft(undefined);
                setShowAddPerson(true);
              }}
              onOpenDescribe={() => setShowDescribe(true)}
              onOpenLinkRelation={() => {
                setLinkInitialPersonId(undefined);
                setShowLinkRelation(true);
              }}
              onOpenAddMemory={() => {
                setEditingMemory(null);
                setShowAddMemory(true);
              }}
              onOpenAddEvent={() => {
                setEditingEvent(null);
                setShowAddEvent(true);
              }}
              onLoadSample={() => {
                setStore(createSampleStore());
                setPerspectivePersonId('');
                notify('Loaded sample family archive.', 'success');
              }}
            />
          )}

          {activeTab === MainTab.TREES && (
            <TreesView
              spaces={store.spaces}
              activeSpace={activeSpace}
              onSwitchSpace={handleSwitchSpace}
              onCreateSpace={handleCreateFriendsSpace}
              trees={scoped.trees}
              activeTreeId={store.activeTreeId}
              onSelectTree={(treeId) => setStore((prev) => ({...prev, activeTreeId: treeId}))}
              persons={scoped.persons}
              relationships={scoped.relationships}
              perspectivePersonId={activePerspectiveId}
              defaultVisualMode={store.preferences.defaultVisualMode}
              connectionStyles={store.preferences.connectionStyles}
              privacyBlur={store.preferences.screenPrivacyEnabled}
              onOpenPerson={setSelectedPersonId}
              onAddPerson={() => {
                setEditingPerson(null);
                setShowAddPerson(true);
              }}
              onOpenLinkRelation={(sourcePersonId) => {
                setLinkInitialPersonId(sourcePersonId);
                setShowLinkRelation(true);
              }}
              onOpenDescribe={() => setShowDescribe(true)}
              onNewTree={() => {
                setEditingTree(null);
                setShowTreeModal(true);
              }}
              onEditTree={(tree) => {
                setEditingTree(tree);
                setShowTreeModal(true);
              }}
              onToggleArchiveTree={handleToggleArchiveTree}
              onDeleteTree={handleDeleteTree}
              onAddExistingToTree={handleAddExistingToTree}
              onMergeTrees={handleMergeTrees}
              onConnectMarriage={handleConnectMarriage}
              onCreateDirectRelation={handleCreateRelation}
              onRemoveDirectConnection={(personAId, personBId) => {
                setStore((prev) => ({
                  ...prev,
                  relationships: prev.relationships.filter(
                    (r) =>
                      !(
                        (r.personAId === personAId && r.personBId === personBId) ||
                        (r.personAId === personBId && r.personBId === personAId)
                      )
                  ),
                }));
                notify('Direct connection removed.');
              }}
              onEditRelationship={(rel) => setEditingRelationship(rel)}
            />
          )}

          {activeTab === MainTab.DISCOVER && (
            <DiscoverView
              persons={scoped.persons}
              relationships={scoped.relationships}
              callingNames={scoped.callingNames}
              perspectivePersonId={activePerspectiveId}
              primaryLanguage={store.preferences.primaryLanguage}
              secondaryLanguage={store.preferences.secondaryLanguage}
              comparisonLanguages={store.preferences.comparisonLanguages}
              rtlPreview={store.preferences.rtlPreviewEnabled}
              privacyBlur={store.preferences.screenPrivacyEnabled}
              initialFromId={discoverPair.fromId}
              initialToId={discoverPair.toId}
              onOpenPerson={setSelectedPersonId}
              onAddPerson={() => {
                setEditingPerson(null);
                setShowAddPerson(true);
              }}
              onOpenDescribe={() => setShowDescribe(true)}
              onLinkBetween={(personAId) => {
                setLinkInitialPersonId(personAId);
                setShowLinkRelation(true);
              }}
              onSaveCallingName={handleSaveCallingName}
              onDeleteCallingName={handleDeleteCallingName}
            />
          )}

          {activeTab === MainTab.EVENTS && (
            <EventsView
              spaces={store.spaces}
              activeSpace={activeSpace}
              onSwitchSpace={handleSwitchSpace}
              onCreateSpace={handleCreateFriendsSpace}
              persons={scoped.persons}
              relationships={scoped.relationships}
              events={scoped.events}
              memories={scoped.memories}
              lendingRecords={scoped.lending}
              dateFormat={store.preferences.dateFormat}
              privacyBlur={store.preferences.screenPrivacyEnabled}
              onOpenPerson={setSelectedPersonId}
              onAddEvent={() => {
                setEditingEvent(null);
                setShowAddEvent(true);
              }}
              onViewMilestone={(m) => setViewingMilestone(m)}
              onEditEvent={(ev) => {
                setEditingEvent(ev);
                setShowAddEvent(true);
              }}
              onDeleteEvent={handleDeleteEvent}
              onAddMemory={() => {
                setMemoryDefaultPersonId(undefined);
                setEditingMemory(null);
                setShowAddMemory(true);
              }}
              onViewMemory={(mem) => setViewingMemory(mem)}
              onEditMemory={(mem) => {
                setEditingMemory(mem);
                setShowAddMemory(true);
              }}
              onDeleteMemory={handleDeleteMemory}
              onAddLending={() => {
                setLendingDefaultPersonId(undefined);
                setEditingLending(null);
                setShowAddLending(true);
              }}
              onViewLending={(rec) => setViewingLending(rec)}
              onEditLending={(rec) => {
                setEditingLending(rec);
                setShowAddLending(true);
              }}
              onToggleLendingSettled={handleToggleLendingSettled}
              onDeleteLending={handleDeleteLending}
            />
          )}

          {activeTab === MainTab.SETTINGS && (
            <SettingsView
              preferences={store.preferences}
              spaces={store.spaces}
              activeSpace={activeSpace}
              personsInActiveSpace={scoped.persons}
              relationshipCount={scoped.relationships.length}
              customTemplates={scoped.customTemplates}
              preSyncBackups={store.preSyncBackups || []}
              onUpdatePrefs={updatePrefs}
              onUpdateConnectionStyles={updateConnectionStyles}
              onSwitchSpace={handleSwitchSpace}
              onCreateSpace={handleCreateSpace}
              onRenameSpace={handleRenameSpace}
              onDeleteSpace={handleDeleteSpace}
              onUpdateSpaceSelf={handleUpdateSpaceSelf}
              onAddTemplate={() => {
                setEditingTemplate(null);
                setShowTemplateModal(true);
              }}
              onEditTemplate={(tpl) => {
                setEditingTemplate(tpl);
                setShowTemplateModal(true);
              }}
              onDeleteTemplate={handleDeleteTemplate}
              onSetPin={handleSetPin}
              onDisablePin={handleDisablePin}
              onLockNow={() => setIsLocked(true)}
              onExportPlain={handleExportPlain}
              onExportEncrypted={handleExportEncrypted}
              onImportText={handleImportText}
              onSavePreSyncBackup={handleSavePreSyncBackup}
              onRestorePreSyncBackup={handleRestorePreSyncBackup}
              onDeletePreSyncBackup={handleDeletePreSyncBackup}
              onLoadSample={() => {
                setStore(createSampleStore());
                setPerspectivePersonId('');
                notify('Reloaded sample family archive.', 'success');
              }}
              onResetWorkspace={() => {
                setStore(createEmptyStore());
                setPerspectivePersonId('');
                notify('Workspace cleared.', 'warning');
              }}
              wsConnected={wsConnected}
              syncRefreshToken={syncRefreshToken}
              onOpenWifiReview={handleOpenWifiReview}
              onNotify={notify}
            />
          )}
        </main>

        {/* Android-parity 5-tab Bottom Navigation Bar for compact/mobile viewports */}
        <nav
          aria-label="Main navigation"
          className="flex shrink-0 items-center justify-around border-t border-[var(--rm-border)] bg-[var(--rm-surface)] px-1 py-1.5 lg:hidden"
        >
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveTab(item.id)}
                className={`flex min-w-0 flex-1 flex-col items-center justify-center gap-0.5 rounded-xl px-1.5 py-1.5 text-[11px] font-medium transition cursor-pointer ${
                  active
                    ? 'bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
                    : 'text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)]'
                }`}
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span className="truncate whitespace-nowrap">{item.label}</span>
              </button>
            );
          })}
        </nav>
      </div>

      {/* Person Profile Slide-Over Drawer */}
      <PersonProfileDrawer
        person={selectedPerson}
        persons={scoped.persons}
        trees={scoped.trees}
        events={scoped.events}
        relationships={scoped.relationships}
        privateContact={scoped.contacts.find((c) => c.personId === selectedPersonId)}
        memories={scoped.memories}
        lendingRecords={scoped.lending}
        perspectivePersonId={activePerspectiveId}
        dateFormat={store.preferences.dateFormat}
        privacyBlur={store.preferences.screenPrivacyEnabled}
        onClose={() => setSelectedPersonId(null)}
        onEdit={(p) => {
          setEditingPerson(p);
          setQuickLinkDraft(undefined);
          setShowAddPerson(true);
        }}
        onUpdatePhoto={handleUpdatePhoto}
        onUpdateBirthOrder={handleUpdateBirthOrder}
        onSetPerspective={(pid) => {
          setPerspectivePersonId(pid);
          notify('Perspective updated.', 'success');
        }}
        onViewInTree={(pid) => {
          const containingTree = scoped.trees.find((t) => t.personIds.includes(pid));
          if (containingTree) {
            setStore((prev) => ({...prev, activeTreeId: containingTree.id}));
          }
          setPerspectivePersonId(pid);
          setSelectedPersonId(null);
          setActiveTab(MainTab.TREES);
        }}
        onOpenTree={(treeId) => {
          setStore((prev) => ({...prev, activeTreeId: treeId}));
          setSelectedPersonId(null);
          setActiveTab(MainTab.TREES);
        }}
        onNewTree={() => {
          setEditingTree(null);
          setShowTreeModal(true);
        }}
        onToggleFavorite={handleToggleFavorite}
        onDeletePerson={handleDeletePerson}
        onEditRelationship={(rel) => setEditingRelationship(rel)}
        onDeleteRelationship={handleDeleteRelationship}
        onOpenMemoryFolder={(pid) => setMemoryFolderPersonId(pid)}
        onAddMemoryForPerson={(pid) => {
          setMemoryDefaultPersonId(pid);
          setEditingMemory(null);
          setShowAddMemory(true);
        }}
        onAddLendingForPerson={(pid) => {
          setLendingDefaultPersonId(pid);
          setEditingLending(null);
          setShowAddLending(true);
        }}
        onQuickAddRelative={(targetId, role) => {
          setEditingPerson(null);
          setQuickLinkDraft({targetId, role});
          setShowAddPerson(true);
        }}
        onLinkFromPerson={(pid) => {
          setLinkInitialPersonId(pid);
          setShowLinkRelation(true);
        }}
        onFindPath={(fromId, toId) => {
          setDiscoverPair({fromId, toId});
          setSelectedPersonId(null);
          setActiveTab(MainTab.DISCOVER);
        }}
        onSelectPerson={(pid) => setSelectedPersonId(pid)}
      />

      {/* Modals */}
      {showAddPerson && (
        <AddEditPersonModal
          editing={editingPerson}
          existingContact={
            editingPerson
              ? scoped.contacts.find((c) => c.personId === editingPerson.id)
              : undefined
          }
          persons={scoped.persons}
          initialQuickLink={quickLinkDraft}
          onClose={() => {
            setShowAddPerson(false);
            setEditingPerson(null);
            setQuickLinkDraft(undefined);
          }}
          onSave={handleSavePerson}
        />
      )}

      {showRenameSpace && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          onClick={() => setShowRenameSpace(false)}
        >
          <form
            onClick={(e) => e.stopPropagation()}
            onSubmit={(e) => {
              e.preventDefault();
              const trimmed = renameSpaceDraft.trim();
              if (!trimmed) return;
              handleRenameSpace(activeSpace.id, trimmed);
              setShowRenameSpace(false);
            }}
            className="w-full max-w-sm space-y-4 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 shadow-2xl"
          >
            <div className="flex items-center justify-between border-b border-[var(--rm-border)] pb-3">
              <h2 className="text-base font-bold text-[var(--rm-ink)]">Edit Family Space</h2>
              <button
                type="button"
                onClick={() => setShowRenameSpace(false)}
                className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                aria-label="Close dialog"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Space Name
              </label>
              <input
                type="text"
                value={renameSpaceDraft}
                onChange={(e) => setRenameSpaceDraft(e.target.value)}
                autoFocus
                placeholder="e.g. Sundaram Family"
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowRenameSpace(false)}
                className="rounded-lg border border-[var(--rm-border)] px-3.5 py-2 text-xs font-medium text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={!renameSpaceDraft.trim()}
                className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] hover:opacity-90 disabled:opacity-45 cursor-pointer"
              >
                Save Name
              </button>
            </div>
          </form>
        </div>
      )}

      {showLinkRelation && (
        <LinkRelationModal
          persons={scoped.persons}
          customTemplates={scoped.customTemplates}
          initialPersonAId={linkInitialPersonId}
          onClose={() => {
            setShowLinkRelation(false);
            setLinkInitialPersonId(undefined);
          }}
          onCreate={handleCreateRelation}
        />
      )}

      {showDescribe && (
        <DescribeRelationModal
          selfPersonName={selfPerson?.fullName || 'You'}
          onClose={() => setShowDescribe(false)}
          onCommit={handleCommitDescribed}
        />
      )}

      {showAddEvent && (
        <AddEventModal
          persons={scoped.persons}
          editing={editingEvent}
          onClose={() => {
            setShowAddEvent(false);
            setEditingEvent(null);
          }}
          onSave={handleSaveEvent}
        />
      )}

      {showAddMemory && (
        <AddMemoryModal
          persons={scoped.persons}
          editing={editingMemory}
          defaultPersonId={memoryDefaultPersonId}
          onClose={() => {
            setShowAddMemory(false);
            setEditingMemory(null);
            setMemoryDefaultPersonId(undefined);
          }}
          onSave={handleSaveMemory}
        />
      )}

      {showAddLending && (
        <AddLendingModal
          persons={scoped.persons}
          editing={editingLending}
          defaultPersonId={lendingDefaultPersonId}
          onClose={() => {
            setShowAddLending(false);
            setEditingLending(null);
            setLendingDefaultPersonId(undefined);
          }}
          onQuickCreatePerson={(name) => {
            const newId = generateId('p');
            const now = new Date().toISOString();
            const sid = activeSpace.id;
            setStore((prev) => ({
              ...prev,
              persons: [
                ...prev.persons,
                {
                  id: newId,
                  spaceId: sid,
                  fullName: name,
                  nickname: '',
                  gender: Gender.UNKNOWN,
                  birthDate: '',
                  deathDate: '',
                  birthOrder: BirthOrder.UNKNOWN,
                  living: true,
                  photoUri: '',
                  country: '',
                  state: '',
                  city: '',
                  occupation: '',
                  languagesSpoken: ['en'],
                  notes: '',
                  isFavorite: false,
                  updatedAt: now,
                },
              ],
              trees: prev.trees.map((t) =>
                t.id === prev.activeTreeId && !t.personIds.includes(newId)
                  ? {...t, personIds: [...t.personIds, newId], updatedAt: now}
                  : t,
              ),
            }));
            notify(`Added ${name}.`, 'success');
            return newId;
          }}
          onSave={handleSaveLending}
        />
      )}

      {showTreeModal && (
        <TreeInfoModal
          editing={editingTree}
          trees={scoped.trees}
          onClose={() => {
            setShowTreeModal(false);
            setEditingTree(null);
          }}
          onSave={handleSaveTree}
        />
      )}

      {editingRelationship && (
        <EditRelationshipModal
          relationship={editingRelationship}
          persons={scoped.persons}
          onClose={() => setEditingRelationship(null)}
          onSave={handleUpdateRelationship}
          onDelete={(relId) => {
            handleDeleteRelationship(relId);
            setEditingRelationship(null);
          }}
        />
      )}

      {showTemplateModal && (
        <ConnectionTemplateModal
          editing={editingTemplate}
          onClose={() => {
            setShowTemplateModal(false);
            setEditingTemplate(null);
          }}
          onSave={handleSaveTemplate}
        />
      )}

      {memoryFolderPersonId && scoped.persons.find((p) => p.id === memoryFolderPersonId) && (
        <PersonMemoryFolderModal
          person={scoped.persons.find((p) => p.id === memoryFolderPersonId)!}
          memories={scoped.memories}
          dateFormat={store.preferences.dateFormat}
          privacyBlur={store.preferences.screenPrivacyEnabled}
          onClose={() => setMemoryFolderPersonId(null)}
          onAddMemoryForPerson={(pid) => {
            setMemoryDefaultPersonId(pid);
            setEditingMemory(null);
            setShowAddMemory(true);
          }}
          onEditMemory={(mem) => {
            setEditingMemory(mem);
            setShowAddMemory(true);
          }}
          onDeleteMemory={handleDeleteMemory}
        />
      )}

      {viewingMilestone && (
        <MilestoneDetailModal
          milestone={viewingMilestone}
          persons={scoped.persons}
          dateFormat={store.preferences.dateFormat}
          onClose={() => setViewingMilestone(null)}
          onSelectPerson={(pid) => {
            setViewingMilestone(null);
            setSelectedPersonId(pid);
          }}
          onEdit={(ev) => {
            setViewingMilestone(null);
            setEditingEvent(ev);
            setShowAddEvent(true);
          }}
          onDelete={(id) => {
            handleDeleteEvent(id);
            setViewingMilestone(null);
          }}
        />
      )}

      {viewingMemory && (
        <MemoryDetailModal
          memory={viewingMemory}
          persons={scoped.persons}
          dateFormat={store.preferences.dateFormat}
          privacyBlur={store.preferences.screenPrivacyEnabled}
          onClose={() => setViewingMemory(null)}
          onSelectPerson={(pid) => {
            setViewingMemory(null);
            setSelectedPersonId(pid);
          }}
          onEdit={(mem) => {
            setViewingMemory(null);
            setEditingMemory(mem);
            setShowAddMemory(true);
          }}
          onDelete={(id) => {
            handleDeleteMemory(id);
            setViewingMemory(null);
          }}
        />
      )}

      {viewingLending && (
        <LendingDetailModal
          record={viewingLending}
          person={scoped.persons.find((p) => p.id === viewingLending.personId)}
          dateFormat={store.preferences.dateFormat}
          onClose={() => setViewingLending(null)}
          onSelectPerson={(pid) => {
            setViewingLending(null);
            setSelectedPersonId(pid);
          }}
          onToggleSettled={(id) => {
            handleToggleLendingSettled(id);
            setViewingLending((prev) => (prev ? {...prev, settled: !prev.settled} : null));
          }}
          onEdit={(rec) => {
            setViewingLending(null);
            setEditingLending(rec);
            setShowAddLending(true);
          }}
          onDelete={(id) => {
            handleDeleteLending(id);
            setViewingLending(null);
          }}
        />
      )}

      {pendingEncryptedText && (
        <DecryptPromptModal
          error={decryptError}
          onClose={() => setPendingEncryptedText(null)}
          onUnlock={handleDecryptAndReview}
        />
      )}

      {showLanSyncModal && (
        <LanSyncQuickModal
          wsConnected={wsConnected}
          refreshToken={syncRefreshToken}
          onClose={() => setShowLanSyncModal(false)}
          onOpenReview={handleOpenWifiReview}
          onNotify={notify}
        />
      )}

      {syncDiffs && (() => {
        const previewMerged = applySnapshotDiff(store, syncDiffs);
        const integrityWarnings = computeIntegrityWarnings(
          previewMerged.spaces,
          previewMerged.trees,
          previewMerged.persons,
          previewMerged.relationships,
          previewMerged.privateContacts,
          previewMerged.events,
          previewMerged.memories,
          previewMerged.lendingRecords,
        );
        return (
          <MasterReviewModal
            diffs={syncDiffs}
            sourceLabel={pendingSyncSource?.sourceLabel}
            integrityWarnings={integrityWarnings}
            isCommitting={isCommittingSync}
            onClose={() => {
              setSyncDiffs(null);
              setPendingSyncSource(null);
            }}
            onChangeResolution={(key, res) =>
              setSyncDiffs((prev) =>
                prev ? prev.map((d) => (d.key === key ? {...d, resolution: res} : d)) : prev,
              )
            }
            onBulkResolution={(res) =>
              setSyncDiffs((prev) => (prev ? prev.map((d) => ({...d, resolution: res})) : prev))
            }
            onCommit={handleCommitSync}
          />
        );
      })()}

      {/* Offline Indicator */}
      <OfflineIndicator />

      {/* Toast Notifications */}
      {toasts.length > 0 && (
        <div className="fixed bottom-20 right-4 z-50 flex flex-col gap-2 lg:bottom-4">
          {toasts.map((t) => (
            <div
              key={t.id}
              className={`rounded-lg border px-4 py-2.5 text-xs font-medium shadow-lg ${
                t.tone === 'success'
                  ? 'border-emerald-700/30 bg-emerald-700 text-white'
                  : t.tone === 'error'
                    ? 'border-rose-700/30 bg-rose-700 text-white'
                    : t.tone === 'warning'
                      ? 'border-amber-600/30 bg-amber-600 text-white'
                      : 'border-[var(--rm-border)] bg-[var(--rm-primary)] text-[var(--rm-on-primary)]'
              }`}
            >
              {t.message}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
