package com.manageengine.ads.fw.common.incident.adapter;

import com.manageengine.ads.fw.common.response.BaseStatusCode;

public interface IncidentUtilAdapter {
   boolean isAccessGrantedForViewingAllIncidents(Long var1) throws Exception;

   boolean isAccessGrantedForViewingMyIncidents(Long var1) throws Exception;

   boolean isAccessGrantedToCreateIncident(Long var1) throws Exception;

   boolean isAccessGrantedForAssigningTechnicians(Long var1) throws BaseStatusCode;

   boolean isAccessGrantedForViewIncident(Long var1, Long var2) throws Exception;

   boolean isAccessGrantedForEditIncident(Long var1, Long var2) throws Exception;

   boolean isAccessGrantedToDeleteIncidents(Long var1, Long[] var2) throws Exception;

   boolean isAccessGrantedToCreateOrEditRule(Long var1, Long... var2);

   boolean isAccessGrantedToDeleteRules(Long var1, Long[] var2);

   boolean isIncidentFeatureAllowed(Long var1) throws Exception;

   default boolean isIncidentWorkbenchExportAvailable() {
      return Boolean.TRUE;
   }
}
