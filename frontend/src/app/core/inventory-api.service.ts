import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  Asset,
  Assignment,
  AuditLog,
  Dashboard,
  Department,
  DepartmentAccountability,
  EmployeeAccountability,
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

  assets(query: { q?: string; departmentId?: string; category?: string; status?: string }): Observable<Page<Asset>> {
    let params = new HttpParams().set('size', '200');
    if (query.q) {
      params = params.set('q', query.q);
    }
    if (query.departmentId) {
      params = params.set('departmentId', query.departmentId);
    }
    if (query.category) {
      params = params.set('category', query.category);
    }
    if (query.status) {
      params = params.set('status', query.status);
    }
    return this.http.get<Page<Asset>>(`${this.base}/assets`, { params });
  }

  asset(id: string): Observable<Asset> {
    return this.http.get<Asset>(`${this.base}/assets/${id}`);
  }

  createAsset(body: unknown): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets`, body);
  }

  updateAsset(id: string, body: unknown): Observable<Asset> {
    return this.http.patch<Asset>(`${this.base}/assets/${id}`, body);
  }

  retireAsset(id: string, reason: string): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets/${id}/retire`, { reason });
  }

  unretireAsset(id: string, status: string): Observable<Asset> {
    return this.http.post<Asset>(`${this.base}/assets/${id}/unretire`, { status });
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
