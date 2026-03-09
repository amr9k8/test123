package com.zoho.waf.core.event.resource;

import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.event.EventConstant;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class FileResourceAccessEvent extends ResourceAccessEvent {
   private String path;

   public FileResourceAccessEvent(String name, Attack attack, String path, ResourceAccessEvent.RESOURCE_ACCESS_STATUS resourceAccessStatus) {
      super(name, attack, AppResource.RESOURCE_TYPE.FILE, resourceAccessStatus);
      this.path = path;
   }

   public FileResourceAccessEvent(String name, Attack attack, String dbQuery, String errorMessage) {
      super(name, attack, AppResource.RESOURCE_TYPE.FILE, errorMessage);
      this.path = dbQuery;
   }

   public FileResourceAccessEvent(DataFormat data) {
      super(data);
      this.path = data.getString(EventConstant.EventField.FILE_PATH.getName());
   }

   public String getFilePath() {
      return this.path;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put(EventConstant.EventField.FILE_PATH.getName(), this.getFilePath());
      return data;
   }
}
