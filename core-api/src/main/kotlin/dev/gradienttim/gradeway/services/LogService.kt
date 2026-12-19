/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.entity.log.AuditLogEntity
import dev.gradienttim.gradeway.query.Repository
import dev.gradienttim.gradeway.services.log.AuditLogService

/**
 * Service for recording and reading audit logs.
 *
 * Queries return the newest entries first unless another order is requested.
 */
interface LogService : AuditLogService, Repository<AuditLogEntity>
