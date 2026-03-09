package com.zoho.waf.api.resourceaccess;

import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.concurrent.atomic.AtomicLong;

public abstract class ResourceAccess<R extends AppResource, A extends ResourceAccess<R, A>> {
   private AtomicLong accessedTime;
   private R resource;

   public ResourceAccess(R resource) {
      this.accessedTime = new AtomicLong(System.currentTimeMillis());
      this.resource = resource;
   }

   public ResourceAccess(DataFormat data) {
      this.resource = AppResource.getInstance(data.getFirstChildAsFormat("RESOURCE"));
      this.accessedTime = new AtomicLong(WAFCommonUtil.toLong(data.get("ACCESSED_TIME")));
   }

   public long getAccessedTime() {
      return this.accessedTime.get();
   }

   public R getResource() {
      return this.resource;
   }

   protected void update(A resourceAccess) {
      this.accessedTime.set(resourceAccess.getAccessedTime());
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.putChildViaFormat("RESOURCE", this.getResource().getData(formatter));
      data.put("ACCESSED_TIME", this.getAccessedTime());
      return data;
   }
}
