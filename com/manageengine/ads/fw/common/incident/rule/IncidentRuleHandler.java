package com.manageengine.ads.fw.common.incident.rule;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentBasicDataUpdater;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentTabDataUpdater;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.UUID;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentRuleHandler<T> implements Serializable {
   private static final Logger LOGGER = Logger.getLogger(IncidentRuleHandler.class.getName());
   private ArrayList<IncidentRule> rules = new ArrayList<>();
   private JSONObject defaultStatusData = new JSONObject();
   private final ReadWriteLock rwLock = new ReentrantReadWriteLock(true);

   public IncidentRuleHandler() {
      try {
         this.refreshAllIncidentRules();
      } catch (DataAccessException var2) {
         LOGGER.log(Level.SEVERE, "Exception while populating incident rules : ", (Throwable)var2);
      }
   }

   public ArrayList<IncidentRule> getRules() {
      return this.rules;
   }

   public void refreshAllIncidentRules() throws DataAccessException {
      this.rwLock.writeLock().lock();

      try {
         this.rules.clear();
         this.populateIncidentRules();
         this.fillDefaultStatusData();
      } finally {
         this.rwLock.writeLock().unlock();
      }
   }

   private void fillDefaultStatusData() {
      if (this.defaultStatusData.length() == 0) {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentStatus"));
         selectQuery.addSelectColumn(Column.getColumn("ADSIncidentStatus", "*"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidentStatus", "IS_DEFAULT"), true, 0));

         try {
            DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
            if (dataObject.containsTable("ADSIncidentStatus")) {
               Long statusId = (Long)dataObject.getFirstValue("ADSIncidentStatus", "STATUS_ID");
               this.defaultStatusData.put("SERVER_VALUE", statusId);
            }
         } catch (DataAccessException var4) {
            LOGGER.log(Level.SEVERE, "Exception while setting default status data : ", (Throwable)var4);
         }
      }
   }

   public JSONArray process(T objectToBeMatchedWithCriteria) {
      JSONArray resultJsonArray = new JSONArray();
      this.rwLock.readLock().lock();

      try {
         for (IncidentRule incidentRule : this.rules) {
            if (incidentRule.check(objectToBeMatchedWithCriteria) && incidentRule.hasReachedThreshold(objectToBeMatchedWithCriteria)) {
               this.createIncident(incidentRule, objectToBeMatchedWithCriteria);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing...", (Throwable)var8);
      } finally {
         this.rwLock.readLock().unlock();
      }

      return resultJsonArray;
   }

   private void createIncident(IncidentRule incidentRule, T objectToBeMatchedWithCriteria) {
      try {
         JSONObject createJson = new JSONObject();
         createJson.put("INCIDENT_NAME", incidentRule.getIncidentRuleName() + "_" + UUID.randomUUID() + " (" + new Timestamp(System.currentTimeMillis()) + ")");
         JSONObject severityData = new JSONObject();
         severityData.put("SERVER_VALUE", incidentRule.getIncidentSeverityId());
         createJson.put("SEVERITY", severityData);
         if (this.defaultStatusData != null && this.defaultStatusData.length() > 0) {
            createJson.put("STATUS", this.defaultStatusData);
         }

         createJson.put(
            "INCIDENT_DESCRIPTION",
            incidentRule.getResourceBundle().getString("ads.incident.created_incident_rule_description") + incidentRule.getIncidentRuleName()
         );
         if (incidentRule.getAssignToUserId() > 0L) {
            JSONObject assigneeData = new JSONObject();
            assigneeData.put("SERVER_VALUE", incidentRule.getAssignToUserId());
            assigneeData.put("CLIENT_VALUE", incidentRule.getAssignToUserName());
            createJson.put("ASSIGNEE", assigneeData);
         }

         createJson = IncidentBasicDataUpdater.createIncident(incidentRule.getRuleCreatedByUserId(), createJson, false, incidentRule.getRuleLocale(), true);
         if (createJson.has("INCIDENT_ID")) {
            Long incidentId = createJson.getLong("INCIDENT_ID");
            IncidentTabDataUpdater.createIncidentFromRule(
               incidentId,
               incidentRule.getRuleCreatedByUserId(),
               createJson.getLong("CREATED_TIME"),
               objectToBeMatchedWithCriteria,
               incidentRule.getRuleLocale()
            );
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while creating incident from rule : ", (Throwable)var6);
      }
   }

   private void populateIncidentRules() throws DataAccessException {
      DataObject dataObject = this.getIncidentRulesWithCriteriaDO();
      if (dataObject != null && !dataObject.isEmpty()) {
         Iterator<Row> incidentRulesIterator = dataObject.getRows("ADSIncidentRules");

         while (incidentRulesIterator.hasNext()) {
            Row incidentRulesRow = incidentRulesIterator.next();
            IncidentRule incidentRule = IncidentAdapterFactory.getIncidentRuleAdapter().getIncidentRuleInstance(incidentRulesRow, dataObject);
            this.rules.add(incidentRule);
         }
      }
   }

   private DataObject getIncidentRulesWithCriteriaDO() throws DataAccessException {
      Criteria enableCriteria = new Criteria(Column.getColumn("ADSIncidentRules", "IS_ENABLED"), true, 0);
      SelectQuery selectQuery = IncidentDBUtil.getIncidentRuleSelectQuery(null, enableCriteria);
      IncidentAdapterFactory.getIncidentRuleAdapter().modifyRuleSelectQuery(selectQuery);
      return DBHandler.getPersistenceObject().get(selectQuery);
   }
}
