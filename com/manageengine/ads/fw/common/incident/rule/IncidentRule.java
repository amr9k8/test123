package com.manageengine.ads.fw.common.incident.rule;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class IncidentRule<T> implements Serializable {
   private String incidentRuleName = null;
   private Long incidentRuleId = null;
   private Long assignToUserId = -1L;
   private String assignToUserName = "-";
   private Long ruleCreatedByUserId = -1L;
   private String ruleCreatedByUserName = "-";
   private Long incidentSeverityId = -1L;
   private Long incidentThresholdValue = -1L;
   private Long incidentThresholdTimeRange = -1L;
   private ADSResourceBundle resourceBundle;
   private Locale ruleLocale;
   private static final Logger LOGGER = Logger.getLogger(IncidentRule.class.getName());
   private List<IncidentRuleCriteria<T>> incidentRuleCriteriaList = new ArrayList<>();

   public Long getAssignToUserId() {
      return this.assignToUserId;
   }

   public String getAssignToUserName() {
      return this.assignToUserName;
   }

   public String getIncidentRuleName() {
      return this.incidentRuleName;
   }

   public Long getIncidentRuleId() {
      return this.incidentRuleId;
   }

   public Long getRuleCreatedByUserId() {
      return this.ruleCreatedByUserId;
   }

   public String getRuleCreatedByUserName() {
      return this.ruleCreatedByUserName;
   }

   public Long getIncidentSeverityId() {
      return this.incidentSeverityId;
   }

   public List<IncidentRuleCriteria<T>> getIncidentRuleCriteriaList() {
      return this.incidentRuleCriteriaList;
   }

   public void setIncidentRuleCriteriaList(ArrayList<IncidentRuleCriteria<T>> incidentRuleCriteriaList) {
      this.incidentRuleCriteriaList = incidentRuleCriteriaList;
   }

   public void setIncidentRuleName(String incidentRuleName) {
      this.incidentRuleName = incidentRuleName;
   }

   public void setIncidentRuleId(Long incidentRuleId) {
      this.incidentRuleId = incidentRuleId;
   }

   public void setAssignToUserId(Long assignToUserId) {
      this.assignToUserId = assignToUserId;
   }

   public void setAssignToUserName(String assignToUserName) {
      this.assignToUserName = assignToUserName;
   }

   public void setRuleCreatedByUserId(Long ruleCreatedByUserId) {
      this.ruleCreatedByUserId = ruleCreatedByUserId;
   }

   public void setRuleCreatedByUserName(String ruleCreatedByUserName) {
      this.ruleCreatedByUserName = ruleCreatedByUserName;
   }

   public void setIncidentSeverityId(Long incidentSeverityId) {
      this.incidentSeverityId = incidentSeverityId;
   }

   public Long getIncidentThresholdValue() {
      return this.incidentThresholdValue;
   }

   public void setIncidentThresholdValue(Long incidentThresholdValue) {
      this.incidentThresholdValue = incidentThresholdValue;
   }

   public Long getIncidentThresholdTimeRange() {
      return this.incidentThresholdTimeRange;
   }

   public void setIncidentThresholdTimeRange(Long incidentThresholdTimeRange) {
      this.incidentThresholdTimeRange = incidentThresholdTimeRange;
   }

   public void setRuleLocale(Locale ruleLocale) {
      this.ruleLocale = ruleLocale;
   }

   public Locale getRuleLocale() {
      return this.ruleLocale;
   }

   public void setResourceBundle(ADSResourceBundle resourceBundle) {
      this.resourceBundle = resourceBundle;
   }

   public ADSResourceBundle getResourceBundle() {
      return this.resourceBundle;
   }

   public IncidentRule(Row incidentRuleRow, DataObject incidentRuleDo) {
      try {
         this.setIncidentRuleName((String)incidentRuleRow.get("INCIDENT_RULE_NAME"));
         this.setIncidentRuleId((Long)incidentRuleRow.get("INCIDENT_RULE_ID"));
         this.setRuleCreatedByUserId((Long)incidentRuleRow.get("CREATED_BY_USER_ID"));
         this.setRuleCreatedByUserName((String)incidentRuleRow.get("CREATED_BY"));
         this.setIncidentSeverityId((Long)incidentRuleRow.get("INCIDENT_SEVERITY_ID"));
         Long thresholdValue = (Long)incidentRuleRow.get("THRESHOLD_VALUE");
         if (thresholdValue != null && thresholdValue > 0L) {
            this.setIncidentThresholdValue(thresholdValue);
         }

         Long thresholdTimeRange = (Long)incidentRuleRow.get("THRESHOLD_TIME_RANGE");
         if (thresholdTimeRange != null && thresholdTimeRange > 0L) {
            this.setIncidentThresholdTimeRange(thresholdTimeRange);
         }

         this.getUserDetails(incidentRuleDo);
         this.populateIncidentRuleCriteriaList(incidentRuleDo);
         this.setRuleLocale(UserHandler.getUserAdapter().getLocale(this.getRuleCreatedByUserId()));
         this.setResourceBundle(I18N.getInstance().getBundle(this.getRuleLocale()));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception creating incident rule instance : ", (Throwable)var5);
      }
   }

   public abstract void populateIncidentRuleCriteriaList(DataObject var1) throws DataAccessException;

   private void getUserDetails(DataObject doo) throws DataAccessException {
      Iterator<Row> incidentVsUserRows = doo.getRows(
         "ADSIncidentRuleVsUser", new Criteria(Column.getColumn("ADSIncidentRuleVsUser", "INCIDENT_RULE_ID"), this.incidentRuleId, 0)
      );

      while (incidentVsUserRows.hasNext()) {
         Row incidentVsUserRow = incidentVsUserRows.next();
         this.setAssignToUserId((Long)incidentVsUserRow.get("ASSIGN_TO"));
         this.setAssignToUserName((String)incidentVsUserRow.get("USER_NAME"));
      }
   }

   public abstract boolean check(T var1);

   public abstract boolean hasReachedThreshold(T var1);
}
