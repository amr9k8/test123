package com.manageengine.ads.fw.common.incident.adapter;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IncidentAdapterFactory {
   private static final Logger LOGGER = Logger.getLogger(IncidentAdapterFactory.class.getName());
   private static final IncidentTabAdapter INCIDENT_TAB_DATA_ADAPTER;
   private static final IncidentUtilAdapter INCIDENT_UTIL_ADAPTER;
   private static final IncidentDetailsAdapter INCIDENT_DETAILS_ADAPTER;
   private static final IncidentRuleAdapter INCIDENT_RULE_ADAPTER;

   public static IncidentUtilAdapter getIncidentUtilAdapter() {
      return INCIDENT_UTIL_ADAPTER;
   }

   public static IncidentDetailsAdapter getIncidentDetailsAdapter() {
      return INCIDENT_DETAILS_ADAPTER;
   }

   public static IncidentTabAdapter getIncidentTabDataAdapter() {
      return INCIDENT_TAB_DATA_ADAPTER;
   }

   public static IncidentRuleAdapter getIncidentRuleAdapter() {
      return INCIDENT_RULE_ADAPTER;
   }

   static {
      IncidentUtilAdapter incidentUtilAdapter = null;
      IncidentDetailsAdapter incidentDetailsAdapter = null;
      IncidentTabAdapter incidentTabAdapter = null;
      IncidentRuleAdapter incidentRuleAdapter = null;

      try {
         incidentUtilAdapter = (IncidentUtilAdapter)ObjectFactory.getInstance().getImpl("INCIDENT_UTIL_IMPL");
         incidentDetailsAdapter = (IncidentDetailsAdapter)ObjectFactory.getInstance().getImpl("INCIDENT_DETAILS_IMPL");
         incidentTabAdapter = (IncidentTabAdapter)ObjectFactory.getInstance().getImpl("INCIDENT_TAB_DATA_ADAPTER_IMPL");
         incidentRuleAdapter = (IncidentRuleAdapter)ObjectFactory.getInstance().getImpl("INCIDENT_RULE_ADAPTER_IMPL");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting alert adapter : ", (Throwable)var8);
      } finally {
         INCIDENT_UTIL_ADAPTER = incidentUtilAdapter;
         INCIDENT_DETAILS_ADAPTER = incidentDetailsAdapter;
         INCIDENT_TAB_DATA_ADAPTER = incidentTabAdapter;
         INCIDENT_RULE_ADAPTER = incidentRuleAdapter;
      }
   }
}
