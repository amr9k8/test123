package com.zoho.waf.api.resourceaccess;

import com.zoho.waf.agent.resource.DBResource;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class DBResourceAccess extends ResourceAccess<DBResource, DBResourceAccess> {
   private boolean insert;
   private boolean read;
   private boolean update;
   private boolean delete;
   private boolean create;
   private boolean drop;

   public DBResourceAccess(DBResource dbResource) {
      super(dbResource);
   }

   public DBResourceAccess(DBResource dbResource, boolean insert, boolean read, boolean update, boolean delete, boolean create, boolean drop) {
      super(dbResource);
      this.insert = insert;
      this.read = read;
      this.update = update;
      this.delete = delete;
      this.create = create;
      this.drop = drop;
   }

   public DBResourceAccess(DataFormat data) {
      super(data);
      this.insert = WAFCommonUtil.toBoolean(data.get("INSERT"));
      this.read = WAFCommonUtil.toBoolean(data.get("READ"));
      this.update = WAFCommonUtil.toBoolean(data.get("UPDATE"));
      this.delete = WAFCommonUtil.toBoolean(data.get("DELETE"));
      this.create = WAFCommonUtil.toBoolean(data.get("CREATE"));
      this.drop = WAFCommonUtil.toBoolean(data.get("DROP"));
   }

   public void setInsert(boolean insert) {
      this.insert = insert;
   }

   public boolean isInsert() {
      return this.insert;
   }

   protected void setRead(boolean read) {
      this.read = read;
   }

   public boolean isRead() {
      return this.read;
   }

   protected void setUpdate(boolean update) {
      this.update = update;
   }

   public boolean isUpdate() {
      return this.update;
   }

   protected void setDelete(boolean delete) {
      this.delete = delete;
   }

   protected void setCreate(boolean create) {
      this.create = create;
   }

   public boolean isCreate() {
      return this.create;
   }

   public boolean isDelete() {
      return this.delete;
   }

   public boolean isDrop() {
      return this.drop;
   }

   public void update(DBResourceAccess dbResourceAccess) {
      if (!this.isInsert() && dbResourceAccess.isInsert()) {
         this.setInsert(true);
      }

      if (!this.isRead() && dbResourceAccess.isRead()) {
         this.setRead(true);
      }

      if (!this.isUpdate() && dbResourceAccess.isUpdate()) {
         this.setUpdate(true);
      }

      if (!this.isDelete() && dbResourceAccess.isDelete()) {
         this.setDelete(true);
      }

      super.update(dbResourceAccess);
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.put("INSERT", this.isInsert());
      ro.put("READ", this.isRead());
      ro.put("UPDATE", this.isUpdate());
      ro.put("DELETE", this.isDelete());
      ro.put("CREATE", this.isCreate());
      ro.put("DROP", this.isDrop());
      return ro;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void update(ResourceAccess var1) {
      this.update((DBResourceAccess)var1);
   }
}
