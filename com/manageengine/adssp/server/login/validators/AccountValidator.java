package com.manageengine.adssp.server.login.validators;

public abstract class AccountValidator {
   protected String loginName;
   protected boolean isAccountValid = false;
   protected boolean isLoginAllowed = false;
   protected boolean isPasswordExpired = false;
   protected Long loginId;
   protected String errorMessage;

   public AccountValidator(String loginName) {
      this.loginName = loginName;
      this.loginId = 0L;
      this.errorMessage = null;
   }

   public abstract void validate();

   public boolean isAccountValid() {
      return this.isAccountValid;
   }

   public boolean isLoginAllowed() {
      return this.isLoginAllowed;
   }

   public boolean isPasswordExpired() {
      return this.isPasswordExpired;
   }

   public Long getLoginId() {
      return this.loginId;
   }

   public String getErrorMessage() {
      return this.errorMessage;
   }

   protected void setErrorMessage(String errorMessage) {
      this.errorMessage = errorMessage;
   }
}
