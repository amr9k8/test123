package com.adventnet.customview.service;

import com.adventnet.persistence.DataObject;
import java.util.HashMap;

public class SQTemplateValuesServiceConfiguration implements ServiceConfiguration {
   private String serviceName = "SQTemplateValues";
   private HashMap hashMapValuesForSQTemplates = null;
   private DataObject dataObjectValuesForSQTemplates = null;
   private Object handler = null;
   private Object handlerContext = null;

   public SQTemplateValuesServiceConfiguration(HashMap hashMap) {
      this.hashMapValuesForSQTemplates = hashMap;
   }

   public SQTemplateValuesServiceConfiguration(DataObject dataObject) {
      this.dataObjectValuesForSQTemplates = dataObject;
   }

   public SQTemplateValuesServiceConfiguration(Object handler, Object handlerContext) {
      this.handler = handler;
      this.handlerContext = handlerContext;
   }

   @Override
   public String getServiceName() {
      return this.serviceName;
   }

   public HashMap getValuesFromHashMap() {
      return this.hashMapValuesForSQTemplates;
   }

   public DataObject getValuesFromDO() {
      return this.dataObjectValuesForSQTemplates;
   }

   public Object getHandler() {
      return this.handler;
   }

   public Object getHandlerContext() {
      return this.handlerContext;
   }
}
