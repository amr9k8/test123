package com.zoho.waf.core.event.resource;

import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.event.EventConstant;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class DBResourceAccessEvent extends ResourceAccessEvent {
   private String dbQuery;
   private String dbErrorCode;

   public DBResourceAccessEvent(String name, Attack attack, String dbQuery, ResourceAccessEvent.RESOURCE_ACCESS_STATUS resourceAccessStatus) {
      super(name, attack, AppResource.RESOURCE_TYPE.DB, resourceAccessStatus);
      this.dbQuery = dbQuery;
   }

   public DBResourceAccessEvent(String name, Attack attack, String dbQuery, String dbErrorCode, String dbErrorMessage) {
      super(name, attack, AppResource.RESOURCE_TYPE.DB, dbErrorMessage);
      this.dbQuery = dbQuery;
      this.dbErrorCode = dbErrorCode;
   }

   public DBResourceAccessEvent(DataFormat data) {
      super(data);
      this.dbQuery = data.getString(EventConstant.EventField.DB_QUERY.getName());
      this.dbErrorCode = data.getString(EventConstant.EventField.DB_ERROR_CODE.getName());
   }

   public String getDBQuery() {
      return this.dbQuery;
   }

   public String getDBErrorCode() {
      return this.dbErrorCode;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put(EventConstant.EventField.DB_QUERY.getName(), this.getDBQuery());
      if (this.getDBErrorCode() != null) {
         data.put(EventConstant.EventField.DB_ERROR_CODE.getName(), this.getDBErrorCode());
      }

      return data;
   }
}
