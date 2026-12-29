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
  description: string;
  brand: string | null;
  model: string | null;
  serialNumber: string | null;
  departmentId: string;
  departmentName: string;
  status: string;
  acquiredOn: string | null;
  notes: string | null;
  retiredAt: string | null;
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
  acquiredOn: string;
  endOfLife: string;
  past: boolean;
}

export interface Dashboard {
  totalAssets: number;
  inService: number;
  inStorage: number;
  retired: number;
  assigned: number;
  unassigned: number;
  personnel: number;
  departments: number;
  byCategory: { key: string; label: string; count: number }[];
  byDepartment: { key: string; label: string; count: number }[];
  nearingEndOfLife: EndOfLifeAsset[];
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
