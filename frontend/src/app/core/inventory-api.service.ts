import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  AppNotification,
  Asset,
  AssetType,
  Assignment,
  AuditLog,
  Dashboard,
  Department,
  DepartmentAccountability,
  DisposalRequest,
  EmployeeAccountability,
  LifecycleEvent,
  Location,
  MaintenanceRecord,
  NotificationSettings,
  Page,
  DirectoryEmployee,
  Personnel,
  Recommendation,
  UserAccount,
} from './models';

@Injectable({ providedIn: 'root' })
export class InventoryApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl;

  dashboard(): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${this.base}/dashboard`);
  }

  departments(): Observable<Department[]> {
    return this.http.get<Department[]>(`${this.base}/departments`);
  }

  createDepartment(body: { code: string; name: string }): Observable<Department> {
    return this.http.post<Department>(`${this.base}/departments`, body);
  }

  updateDepartment(id: string, body: { name: string; active: boolean }): Observable<Department> {
    return this.http.patch<Department>(`${this.base}/departments/${id}`, body);
  }

  locations(): Observable<Location[]> {
    return this.http.get<Location[]>(`${this.base}/locations`);
  }

  createLocation(body: unknown): Observable<Location> {
    return this.http.post<Location>(`${this.base}/locations`, body);
  }

  updateLocation(id: string, body: unknown): Observable<Location> {
    return this.http.patch<Location>(`${this.base}/locations/${id}`, body);
  }

  assetTypes(): Observable<AssetType[]> {
    return this.http.get<AssetType[]>(`${this.base}/asset-types`);
  }

  createAssetType(body: unknown): Observable<AssetType> {
    return this.http.post<AssetType>(`${this.base}/asset-types`, body);
  }

  updateAssetType(id: string, body: unknown): Observable<AssetType> {
    return this.http.patch<AssetType>(`${this.base}/asset-types/${id}`, body);
  }

  directoryEmployees(q = ''): Observable<DirectoryEmployee[]> {
    let params = new HttpParams();
    if (q.trim()) {
      params = params.set('q', q.trim());
    }
    return this.http.get<DirectoryEmployee[]>(`${this.base}/personnel/directory`, { params });
  }

  personnel(q = ''): Observable<Page<Personnel>> {
    let params = new HttpParams().set('size', '200');
    if (q.trim()) {
      params = params.set('q', q.trim());
    }
    return this.http.get<Page<Personnel>>(`${this.base}/personnel`, { params });
  }

  createPersonnel(body: unknown): Observable<Personnel> {
    return this.http.post<Personnel>(`${this.base}/personnel`, body);
  }

  importPersonnel(file: File): Observable<{ created: number; updated: number; duplicates: number; messages: string[] }> {
    const data = new FormData();
    data.append('file', file);
    return this.http.post<{ created: number; updated: number; duplicates: number; messages: string[] }>(
      `${this.base}/personnel/import`,
      data,
    );
  }

  syncPersonnel(): Observable<{
    employeesApplied: number;
    deletionsApplied: number;
    skipped: number;
    departmentsSynced: number;
  }> {
    return this.http.post<{
      employeesApplied: number;
      deletionsApplied: number;
      skipped: number;
      departmentsSynced: number;
    }>(`${this.base}/personnel/sync`, {});
  }

  assets(query: {
    q?: string;
    departmentId?: string;
    locationId?: string;
    category?: string;
    assetGroup?: string;
    status?: string;
    assigned?: string;
    warrantyWithinDays?: string;
    eolWithinDays?: string;
  }): Observable<Page<Asset>> {
    let params = new HttpParams().set('size', '200');
    if (query.q) {
      params = params.set('q', query.q);
    }
    if (query.departmentId) {
      params = params.set('departmentId', query.departmentId);
    }
    if (query.locationId) {
      params = params.set('locationId', query.locationId);
    }
    if (query.category) {
      params = params.set('category', query.category);
    }
    if (query.assetGroup) {
      params = params.set('assetGroup', query.assetGroup);
    }
    if (query.status) {
      params = params.set('status', query.status);
    }
    if (query.assigned) {
      params = params.set('assigned', query.assigned);
    }
    if (query.warrantyWithinDays) {
      params = params.set('warrantyWithinDays', query.warrantyWithinDays);
    }
    if (query.eolWithinDays) {
      params = params.set('eolWithinDays', query.eolWithinDays);
    }
    return this.http.get<Page<Asset>>(`${this.base}/assets`, { params });
  }

  asset(id: string): Observable<Asset> {
    return this.http.get<Asset>(`${this.base}/assets/${id}`);
  }

  lookupAsset(code: string): Observable<Asset> {
    return this.http.get<Asset>(`${this.base}/assets/lookup`, {
      params: new HttpParams().set('code', code.trim()),
    });
  }

  nextAssetTag(): Observable<{ assetTag: string }> {
    return this.http.get<{ assetTag: string }>(`${this.base}/assets/next-tag`);
  }

  createAsset(body: unknown): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets`, body);
  }

  updateAsset(id: string, body: unknown): Observable<Asset> {
    return this.http.patch<Asset>(`${this.base}/assets/${id}`, body);
  }

  retireAsset(id: string, reason: string): Observable<DisposalRequest> {
    return this.http.post<DisposalRequest>(`${this.base}/assets/${id}/retire`, { reason });
  }

  unretireAsset(id: string, status: string): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets/${id}/unretire`, { status });
  }

  lifecycle(assetId: string): Observable<LifecycleEvent[]> {
    return this.http.get<LifecycleEvent[]>(`${this.base}/assets/${assetId}/lifecycle`);
  }

  employeeAssets(personnelId: string): Observable<EmployeeAccountability> {
    return this.http.get<EmployeeAccountability>(`${this.base}/personnel/${personnelId}/assignments`);
  }

  departmentAssets(departmentId: string): Observable<DepartmentAccountability> {
    return this.http.get<DepartmentAccountability>(`${this.base}/departments/${departmentId}/accountability`);
  }

  assignToEmployee(assetId: string, personnelId: string): Observable<Assignment> {
    return this.http.post<Assignment>(`${this.base}/assets/${assetId}/assignments`, { personnelId });
  }

  assignments(assetId: string): Observable<Assignment[]> {
    return this.http.get<Assignment[]>(`${this.base}/assets/${assetId}/assignments`);
  }

  assign(assetId: string, employeeNo: string, remarks = ''): Observable<Assignment> {
    return this.http.post<Assignment>(`${this.base}/assets/${assetId}/assignments`, {
      employeeNo,
      remarks: remarks.trim() || null,
    });
  }

  release(assignmentId: string, reason: string): Observable<Assignment> {
    return this.http.post<Assignment>(`${this.base}/assignments/${assignmentId}/release`, { reason });
  }

  maintenance(): Observable<MaintenanceRecord[]> {
    return this.http.get<MaintenanceRecord[]>(`${this.base}/maintenance`);
  }

  assetMaintenance(assetId: string): Observable<MaintenanceRecord[]> {
    return this.http.get<MaintenanceRecord[]>(`${this.base}/maintenance/assets/${assetId}`);
  }

  openMaintenance(body: unknown): Observable<MaintenanceRecord> {
    return this.http.post<MaintenanceRecord>(`${this.base}/maintenance`, body);
  }

  updateMaintenance(id: string, body: unknown): Observable<MaintenanceRecord> {
    return this.http.patch<MaintenanceRecord>(`${this.base}/maintenance/${id}`, body);
  }

  disposals(): Observable<DisposalRequest[]> {
    return this.http.get<DisposalRequest[]>(`${this.base}/disposals`);
  }

  requestDisposal(assetId: string, body: unknown): Observable<DisposalRequest> {
    return this.http.post<DisposalRequest>(`${this.base}/assets/${assetId}/disposals`, body);
  }

  approveDisposal(id: string, notes = ''): Observable<DisposalRequest> {
    return this.http.post<DisposalRequest>(`${this.base}/disposals/${id}/approve`, { notes });
  }

  rejectDisposal(id: string, notes = ''): Observable<DisposalRequest> {
    return this.http.post<DisposalRequest>(`${this.base}/disposals/${id}/reject`, { notes });
  }

  completeDisposal(id: string): Observable<DisposalRequest> {
    return this.http.post<DisposalRequest>(`${this.base}/disposals/${id}/complete`, {});
  }

  notifications(): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(`${this.base}/notifications`);
  }

  unreadCount(): Observable<{ unread: number }> {
    return this.http.get<{ unread: number }>(`${this.base}/notifications/unread-count`);
  }

  markNotificationRead(id: string): Observable<AppNotification> {
    return this.http.post<AppNotification>(`${this.base}/notifications/${id}/read`, {});
  }

  markAllNotificationsRead(): Observable<{ unread: number }> {
    return this.http.post<{ unread: number }>(`${this.base}/notifications/read-all`, {});
  }

  scanNotifications(): Observable<{ created: number }> {
    return this.http.post<{ created: number }>(`${this.base}/notifications/scan`, {});
  }

  notificationSettings(): Observable<NotificationSettings> {
    return this.http.get<NotificationSettings>(`${this.base}/notifications/settings`);
  }

  updateNotificationSettings(body: NotificationSettings): Observable<NotificationSettings> {
    return this.http.put<NotificationSettings>(`${this.base}/notifications/settings`, body);
  }

  report(name: string): Observable<Blob> {
    return this.http.get(`${this.base}/reports/${name}.csv`, { responseType: 'blob' });
  }

  recommendations(): Observable<Page<Recommendation>> {
    return this.http.get<Page<Recommendation>>(`${this.base}/recommendations`, {
      params: new HttpParams().set('size', '100'),
    });
  }

  createRecommendation(body: unknown): Observable<Recommendation> {
    return this.http.post<Recommendation>(`${this.base}/recommendations`, body);
  }

  issueRecommendation(id: string): Observable<Recommendation> {
    return this.http.post<Recommendation>(`${this.base}/recommendations/${id}/issue`, {});
  }

  recommendationPdf(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/recommendations/${id}/pdf`, { responseType: 'blob' });
  }

  users(): Observable<UserAccount[]> {
    return this.http.get<UserAccount[]>(`${this.base}/users`);
  }

  createUser(body: { username: string; password: string; role: string }): Observable<UserAccount> {
    return this.http.post<UserAccount>(`${this.base}/users`, body);
  }

  updateUser(id: string, body: { role: string; active: boolean }): Observable<UserAccount> {
    return this.http.patch<UserAccount>(`${this.base}/users/${id}`, body);
  }

  auditLogs(): Observable<Page<AuditLog>> {
    return this.http.get<Page<AuditLog>>(`${this.base}/audit-logs`, { params: new HttpParams().set('size', '200') });
  }
}
