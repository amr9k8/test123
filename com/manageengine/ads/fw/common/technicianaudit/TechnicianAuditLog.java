package com.manageengine.ads.fw.common.technicianaudit;

public class TechnicianAuditLog {
   private String module;
   private String operation;
   private String action;
   private String status;
   private String oldValue;
   private String newValue;
   private String message;
   private Long processTime;
   private Long time;

   public TechnicianAuditLog() {
      this.time = System.currentTimeMillis();
   }

   public TechnicianAuditLog(String module, String operation, String action) {
      this(module, operation, action, null, null);
   }

   public TechnicianAuditLog(String module, String operation, String action, String oldValue, String newValue) {
      this.module = module;
      this.operation = operation;
      this.action = action;
      this.oldValue = oldValue;
      this.newValue = newValue;
      this.time = System.currentTimeMillis();
   }

   public String getModule() {
      return this.module;
   }

   public void setModule(String module) {
      this.module = module;
   }

   public String getOperation() {
      return this.operation;
   }

   public void setOperation(String operation) {
      this.operation = operation;
   }

   public String getAction() {
      return this.action;
   }

   public void setAction(String action) {
      this.action = action;
   }

   public String getStatus() {
      return this.status;
   }

   public void setStatus(String status) {
      this.processTime = System.currentTimeMillis() - this.time;
      this.status = status;
   }

   public String getOldValue() {
      return this.oldValue;
   }

   public void setOldValue(String oldValue) {
      this.oldValue = oldValue;
   }

   public String getNewValue() {
      return this.newValue;
   }

   public void setNewValue(String newValue) {
      this.newValue = newValue;
   }

   public Long getProcessTime() {
      return this.processTime;
   }

   public void setProcessTime(Long processTime) {
      this.processTime = processTime;
   }

   public Long getTime() {
      return this.time;
   }

   public void setTime(Long time) {
      this.time = time;
   }

   public String getMessage() {
      return this.message;
   }

   public void setMessage(String message) {
      this.message = message;
   }
}
