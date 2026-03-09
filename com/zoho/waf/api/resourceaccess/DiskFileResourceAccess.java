package com.zoho.waf.api.resourceaccess;

import com.zoho.waf.agent.resource.DiskFileResource;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class DiskFileResourceAccess extends ResourceAccess<DiskFileResource, DiskFileResourceAccess> {
   private boolean create;
   private boolean read;
   private boolean update;
   private boolean delete;

   public DiskFileResourceAccess(DiskFileResource diskFileResource, boolean create, boolean read, boolean update, boolean delete) {
      super(diskFileResource);
      this.create = create;
      this.read = read;
      this.update = update;
      this.delete = delete;
   }

   public DiskFileResourceAccess(DataFormat data) {
      super(data);
      this.create = WAFCommonUtil.toBoolean(data.getFirstChildAsFormat("CREATE"));
      this.read = WAFCommonUtil.toBoolean(data.getFirstChildAsFormat("READ"));
      this.update = WAFCommonUtil.toBoolean(data.getFirstChildAsFormat("UPDATE"));
      this.delete = WAFCommonUtil.toBoolean(data.getFirstChildAsFormat("DELETE"));
   }

   protected void setCreate(boolean create) {
      this.create = create;
   }

   public boolean isCreate() {
      return this.create;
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

   public boolean isDelete() {
      return this.delete;
   }

   public void update(DiskFileResourceAccess fileResourceAccess) {
      if (!this.isCreate() && fileResourceAccess.isCreate()) {
         this.setCreate(true);
      }

      if (!this.isRead() && fileResourceAccess.isRead()) {
         this.setRead(true);
      }

      if (!this.isUpdate() && fileResourceAccess.isUpdate()) {
         this.setUpdate(true);
      }

      if (!this.isDelete() && fileResourceAccess.isDelete()) {
         this.setDelete(true);
      }

      super.update(fileResourceAccess);
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.put("CREATE", this.isCreate());
      ro.put("READ", this.isRead());
      ro.put("UPDATE", this.isUpdate());
      ro.put("DELETE", this.isDelete());
      return ro;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void update(ResourceAccess var1) {
      this.update((DiskFileResourceAccess)var1);
   }
}
