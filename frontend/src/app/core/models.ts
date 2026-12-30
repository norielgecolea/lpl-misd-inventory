export interface Page<T> {
  records: T[];
  total: number;
  offset: number;
  limit: number;
}

export interface AuthUser {
  username: string;
  role: 'ADMIN' | 'ASSET_OFFICER';
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  username: string;
  role: AuthUser['role'];
  expiresInMs: number;
}

export interface Department {
  id: string;
  code: string;
  name: string;
  source: string;
  active: boolean;
}

export interface Location {
  id: string;
  building: string;
  room: string;
  notes: string | null;
  active: boolean;
  label: string;
}

export interface AssetType {
  id: string;
  code: string;
  name: string;
  assetGroup: string;
  usefulLifeYears: number;
  requiresComputerSpec: boolean;
  active: boolean;
}

export interface DirectoryEmployee {
  sourceId: number;
  employeeNo: string;
  name: string;
  lpuEmail: string | null;
  department: string | null;
  position: string | null;
}

export interface Personnel {
  id: string;
  employeeNo: string;
  sourceId: number | null;
  name: string;
  lpuEmail: string | null;
  position: string | null;
  departmentId: string | null;
  departmentName: string | null;
  source: string;
  hrAuthoritative: boolean;
  active: boolean;
  deleted: boolean;
  updatedAt: string;
}

export interface ComputerSpecification {
  formFactor: 'DESKTOP' | 'AIO' | 'LAPTOP';
  processor: string | null;
  memory: string | null;
  storage: string | null;
  operatingSystem: string | null;
  hostname: string | null;
  macAddress: string | null;
}

export interface Asset {
  id: string;
  assetTag: string;
  category: string;
  assetTypeId: string;
  assetTypeName: string;
  assetGroup: string;
  description: string;
  brand: string | null;
  model: string | null;
  serialNumber: string | null;
  departmentId: string;
  departmentName: string;
  locationId: string | null;
  locationLabel: string | null;
  status: string;
  acquiredOn: string | null;
  notes: string | null;
  retiredAt: string | null;
  vendor: string | null;
  purchaseOrder: string | null;
  purchaseCost: number | null;
  warrantyStart: string | null;
  warrantyEnd: string | null;
  usefulLifeYears: number | null;
  endOfLife: string | null;
  condition: string | null;
  technicalDetails: Record<string, string>;
  specification: ComputerSpecification | null;
  custodianId: string | null;
  custodianName: string | null;
  custodianEmployeeNo: string | null;
}

export interface HeldAsset {
  assignmentId: string;
  assetId: string;
  assetTag: string;
  category: string;
  description: string;
  assignedAt: string;
}

export interface EmployeeAccountability {
  personnelId: string;
  employeeNo: string;
  name: string;
  departmentName: string | null;
  assets: HeldAsset[];
}

export interface DepartmentAccountability {
  departmentId: string;
  departmentName: string;
  employees: EmployeeAccountability[];
}

export interface Assignment {
  id: string;
  assetId: string;
  assetTag: string;
  personnelId: string;
  employeeNo: string;
  personnelName: string;
  assignedAt: string;
  releasedAt: string | null;
  assignedBy: string;
  releasedBy: string | null;
  releaseReason: string | null;
  active: boolean;
}

export interface LifecycleEvent {
  id: string;
  eventType: string;
  occurredAt: string;
  actorUsername: string | null;
  fromStatus: string | null;
  toStatus: string | null;
  details: string | null;
}

export interface MaintenanceRecord {
  id: string;
  assetId: string;
  assetTag: string;
  kind: string;
  status: string;
  summary: string;
  vendor: string | null;
  cost: number | null;
  notes: string | null;
  openedAt: string;
  closedAt: string | null;
  openedBy: string;
  closedBy: string | null;
}

export interface DisposalRequest {
  id: string;
  assetId: string;
  assetTag: string;
  reason: string;
  method: string;
  status: string;
  requestedBy: string;
  requestedAt: string;
  reviewedBy: string | null;
  reviewedAt: string | null;
  completedAt: string | null;
  reviewNotes: string | null;
}

export interface AppNotification {
  id: string;
  assetId: string | null;
  assetTag: string | null;
  noticeType: string;
  thresholdDays: number;
  title: string;
  body: string;
  readAt: string | null;
  createdAt: string;
}

export interface NotificationSettings {
  eolLeadDays: string;
  warrantyLeadDays: string;
}

export interface RecommendationLine {
  id: string;
  lineNo: number;
  assetId: string;
  assetTag: string;
  category: string;
  description: string;
  remarks: string | null;
}

export interface Recommendation {
  id: string;
  recommendationNo: string;
  departmentId: string;
  departmentName: string;
  personnelId: string | null;
  personnelName: string | null;
  employeeNo: string | null;
  purpose: string;
  status: string;
  issuedAt: string | null;
  issuedBy: string | null;
  createdBy: string;
  createdAt: string;
  lines: RecommendationLine[];
}

export interface EndOfLifeAsset {
  id: string;
  assetTag: string;
  description: string;
  departmentName: string;
  acquiredOn: string | null;
  endOfLife: string;
  past: boolean;
}

export interface WarrantyAsset {
  id: string;
  assetTag: string;
  description: string;
  departmentName: string;
  warrantyEnd: string;
  past: boolean;
}

export interface Dashboard {
  totalAssets: number;
  inService: number;
  inStock: number;
  inStorage: number;
  inRepair: number;
  pendingDisposal: number;
  disposed: number;
  retired: number;
  lost: number;
  assigned: number;
  unassigned: number;
  personnel: number;
  departments: number;
  locations: number;
  byCategory: { key: string; label: string; count: number }[];
  byType: { key: string; label: string; count: number }[];
  byDepartment: { key: string; label: string; count: number }[];
  byLocation: { key: string; label: string; count: number }[];
  nearingEndOfLife: EndOfLifeAsset[];
  warrantyExpiring: WarrantyAsset[];
}

export interface UserAccount {
  id: string;
  username: string;
  role: string;
  active: boolean;
  createdAt: string;
}

export interface AuditLog {
  id: string;
  occurredAt: string;
  actorUsername: string;
  action: string;
  entityType: string;
  details: string | null;
  clientIp: string | null;
}
