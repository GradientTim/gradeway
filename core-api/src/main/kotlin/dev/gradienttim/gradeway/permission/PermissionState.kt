/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.permission

/** The result of checking a permission. */
enum class PermissionState {
  ALLOWED,
  DENIED,

  /** Nothing allows or denies the permission, so it isn't granted either. */
  NOT_SET,
}
