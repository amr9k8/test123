package com.manageengine.ads.fw.common.compliance.reporter.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceCriteriaHandler {
   private static ComplianceCriteriaHandler instance;
   private static final Logger LOGGER = Logger.getLogger(ComplianceCriteriaHandler.class.getName());

   ComplianceCriteriaHandler() {
   }

   public static synchronized ComplianceCriteriaHandler getInstance() {
      if (instance == null) {
         instance = new ComplianceCriteriaHandler();
      }

      return instance;
   }

   public boolean setReportCriteria(JSONObject reqJSON) {
      boolean status = false;
      if (reqJSON.has("LAYOUT_ID") && reqJSON.has("REPORT_CRITERIA")) {
         try {
            Long layoutId = reqJSON.getLong("LAYOUT_ID");
            String reportCriteria = reqJSON.getJSONObject("REPORT_CRITERIA").toString();
            if (layoutId != null && layoutId != 0L && reportCriteria != null && !new JSONObject().toString().equals(reportCriteria)) {
               if (reqJSON.has("TAB_ID")) {
                  Long tabId = reqJSON.getLong("TAB_ID");
                  this.updateReportCriteriaInDB(layoutId, "ComplianceCategoryCriteria", "TAB_ID", tabId, reportCriteria);
               } else if (reqJSON.has("componentId")) {
                  Long componentId = reqJSON.getLong("componentId");
                  this.updateReportCriteriaInDB(layoutId, "ComplianceReportGroupCriteria", "COMPONENT_ID", componentId, reportCriteria);
               }

               status = true;
            }
         } catch (DataAccessException | JSONException var6) {
            LOGGER.log(Level.SEVERE, "Exception in setReportCriteria", (Throwable)var6);
         }
      }

      return status;
   }

   public JSONObject getReportCriteria(JSONObject reqJSON) {
      JSONObject criteriaJSON = new JSONObject();
      Criteria criteria = null;

      try {
         this.addContainerRelatedData(reqJSON);
         Long layoutId = reqJSON.getLong("LAYOUT_ID");
         if (layoutId != null && layoutId != 0L) {
            criteria = this.getCriteriaObjectFromRequest(reqJSON, layoutId);
            if (reqJSON.has("TAB_ID") && criteria == null) {
               Long tabId = reqJSON.getLong("TAB_ID");
               if (tabId != null && tabId != 0L) {
                  criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
                  criteria = criteria.and(new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0));
               }
            }

            if (criteria != null) {
               SelectQuery selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
               selectQuery.setCriteria(criteria);
               DataObject criteriaDO = CommonUtil.getPersistence().get(selectQuery);
               if (criteriaDO != null && criteriaDO.size("ComplianceCategoryCriteria") > 0) {
                  Row criteriaRow = criteriaDO.getRow("ComplianceCategoryCriteria");
                  String reportCriteria = (String)criteriaRow.get("REPORT_CRITERIA");
                  if (reportCriteria != null && !new JSONObject().toString().equals(reportCriteria)) {
                     JSONObject reportCriteriaFromRequest = reqJSON.optJSONObject("REPORT_CRITERIA");
                     if (reportCriteriaFromRequest != null && !reportCriteriaFromRequest.has("SELECTED_ELEMENTS")
                        || reportCriteriaFromRequest == null
                        || !criteriaDO.containsTable("ComplianceReportGroupCriteria")) {
                        criteriaJSON = new JSONObject(reportCriteria);
                     }

                     Long componentId = null;
                     if (criteriaDO.size("ComplianceReportGroup") == 1 && !reqJSON.has("COMPONENT_ID")) {
                        Row complianceReportGroupRow = criteriaDO.getRow("ComplianceReportGroup");
                        componentId = (Long)complianceReportGroupRow.get("COMPONENT_ID");
                     } else if (reqJSON.has("COMPONENT_ID")) {
                        componentId = reqJSON.getLong("COMPONENT_ID");
                     }

                     if (criteriaDO.size("ComplianceReportGroupCriteria") > 0 && componentId != null && componentId != 0L) {
                        Criteria reportGroupRowCriteria = new Criteria(Column.getColumn("ComplianceReportGroupCriteria", "COMPONENT_ID"), componentId, 0);
                        Row innerCriteriaRow = criteriaDO.getRow("ComplianceReportGroupCriteria", reportGroupRowCriteria);
                        if (innerCriteriaRow != null) {
                           JSONObject innerCriteriaJSON = new JSONObject((String)innerCriteriaRow.get("REPORT_CRITERIA"));
                           if (reportCriteriaFromRequest != null && reportCriteriaFromRequest.has("SELECTED_ELEMENTS")) {
                              JSONArray selectedElements = reportCriteriaFromRequest.getJSONArray("SELECTED_ELEMENTS");
                              Iterator keys = innerCriteriaJSON.keys();
                              JSONObject additionalCriteria = new JSONObject();

                              while (keys.hasNext()) {
                                 String key = (String)keys.next();
                                 Object value = innerCriteriaJSON.get(key);
                                 if (value instanceof JSONArray) {
                                    JSONArray groupArray = (JSONArray)value;
                                    JSONArray finalGroupArray = new JSONArray();

                                    for (int i = 0; i < groupArray.length(); i++) {
                                       JSONObject groupObject = groupArray.getJSONObject(i);
                                       if (groupObject.has("GROUP_ID")) {
                                          String groupId = groupObject.get("GROUP_ID").toString();

                                          for (int j = 0; j < selectedElements.length(); j++) {
                                             String selectedElementId = selectedElements.get(j).toString();
                                             if (selectedElementId.equalsIgnoreCase(groupId)) {
                                                finalGroupArray.put(groupObject);
                                             }
                                          }
                                       }
                                    }

                                    additionalCriteria.put(key, finalGroupArray);
                                 } else {
                                    additionalCriteria.put(key, value);
                                 }
                              }

                              criteriaJSON = reportCriteriaFromRequest;
                              if (additionalCriteria.length() > 0) {
                                 criteriaJSON = JSONUtil.appendJSON(reportCriteriaFromRequest, additionalCriteria);
                                 criteriaJSON.put("ADDITIONAL_CRITERIA", true);
                              }
                           } else {
                              criteriaJSON = JSONUtil.appendJSON(criteriaJSON, innerCriteriaJSON);
                           }
                        }
                     }

                     if (criteriaJSON != null && criteriaJSON.length() == 0) {
                        criteriaJSON = new JSONObject(reportCriteria);
                     }
                  }
               } else if (criteriaDO != null
                  && criteriaDO.getFirstRow("ComplianceReportGroup") != null
                  && criteriaDO.getRow("ComplianceReportGroup").get("CRITERIA_NAME") == null) {
                  criteriaJSON.put("CRITERIA_NAME", JSONObject.NULL);
               }
            }
         }
      } catch (DataAccessException | JSONException var26) {
         LOGGER.log(Level.SEVERE, "Exception in getting report Criteria", (Throwable)var26);
      }

      return criteriaJSON;
   }

   public JSONObject getAdditionalCriteria(JSONObject requestJSONObject) throws BaseStatusCode {
      JSONObject responseJSON = new JSONObject();

      try {
         if (requestJSONObject.has("CRITERIA_COMPONENT_ID") && requestJSONObject.has("COMPONENT_ID")
            || requestJSONObject.has("ADDITIONAL_CRITERIA") && requestJSONObject.getJSONObject("ADDITIONAL_CRITERIA").has("CRITERIA_COMPONENT_NAME")) {
            Criteria criteriaComponentCriteria = null;
            long productId = 0L;
            if (requestJSONObject.has("CRITERIA_COMPONENT_ID") && requestJSONObject.has("COMPONENT_ID")) {
               Long criteriaComponentId = requestJSONObject.getLong("CRITERIA_COMPONENT_ID");
               Long componentId = requestJSONObject.getLong("COMPONENT_ID");
               Criteria productIdCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
               productId = ComplianceUtils.getProductId(productIdCriteria, false).get(0);
               criteriaComponentCriteria = new Criteria(
                  Column.getColumn("ComplianceAdditionalCriteriaComponent", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0
               );
            } else if (requestJSONObject.has("ADDITIONAL_CRITERIA") && requestJSONObject.getJSONObject("ADDITIONAL_CRITERIA").has("CRITERIA_COMPONENT_NAME")) {
               String criteriaComponentName = requestJSONObject.getJSONObject("ADDITIONAL_CRITERIA").optString("CRITERIA_COMPONENT_NAME", null);
               criteriaComponentCriteria = new Criteria(
                  Column.getColumn("ComplianceAdditionalCriteriaComponent", "CRITERIA_COMPONENT_NAME"), criteriaComponentName, 0
               );
            }

            Row criteriaComponentRow = CommonUtil.getPersistence()
               .get("ComplianceAdditionalCriteriaComponent", criteriaComponentCriteria)
               .getRow("ComplianceAdditionalCriteriaComponent");
            if (criteriaComponentRow != null) {
               if (requestJSONObject.has("ADDITIONAL_CRITERIA") && requestJSONObject.getJSONObject("ADDITIONAL_CRITERIA").has("CRITERIA_COMPONENT_NAME")) {
                  productId = (Long)criteriaComponentRow.get("PRODUCT_ID");
               }

               String additionRequiredParams = (String)criteriaComponentRow.get("ADDITIONAL_REQUEST_PARAMETERS");
               if (additionRequiredParams != null) {
                  String[] additionalParams = additionRequiredParams.split(",");

                  for (String additionalParameter : additionalParams) {
                     if (!requestJSONObject.has(additionalParameter.trim())) {
                        throw BaseStatusCode.getBaseStatusCode(7427);
                     }
                  }
               }

               String componentName = (String)criteriaComponentRow.get("CRITERIA_COMPONENT_NAME");
               requestJSONObject.put("CRITERIA_COMPONENT_NAME", componentName);
               requestJSONObject.put("ACTION", "GET_ADDITIONAL_CRITERIA");
               Properties params = new Properties();
               params.put("request", URLEncoder.encode(requestJSONObject.toString()));

               try {
                  responseJSON = ComplianceHandler.getComplianceData(productId, "GET_COMPLIANCE_DATA", requestJSONObject, params, null);
               } catch (Exception var13) {
                  throw BaseStatusCode.getBaseStatusCode(7428);
               }
            }
         }

         return responseJSON;
      } catch (DataAccessException var14) {
         LOGGER.log(Level.SEVERE, "Exception in getting additional Criteria", (Throwable)var14);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (JSONException var15) {
         LOGGER.log(Level.SEVERE, "Exception in getting additional Criteria", (Throwable)var15);
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static JSONArray getCriteriaComponentTableFields(JSONObject reqJSON) throws BaseStatusCode {
      JSONArray fieldJSON = new JSONArray();
      if (reqJSON.has("CRITERIA_COMPONENT_ID")) {
         Long criteriaComponentID = reqJSON.optLong("CRITERIA_COMPONENT_ID");
         if (criteriaComponentID != 0L) {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ComplianceAdditionalCriteriaFields"));
            selectQuery.addSelectColumn(Column.getColumn("ComplianceAdditionalCriteriaFields", "*"));
            Criteria viewFieldCriteria = new Criteria(Column.getColumn("ComplianceAdditionalCriteriaFields", "CRITERIA_COMPONENT_ID"), criteriaComponentID, 0);
            selectQuery.setCriteria(viewFieldCriteria);
            selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceAdditionalCriteriaFields", "ORDER"), true));
            DataObject criteriaFieldDO = null;

            try {
               criteriaFieldDO = CommonUtil.getPersistence().get(selectQuery);
               if (criteriaFieldDO != null && criteriaFieldDO.containsTable("ComplianceAdditionalCriteriaFields")) {
                  Iterator<Row> criteriaFieldRows = criteriaFieldDO.getRows("ComplianceAdditionalCriteriaFields");

                  while (criteriaFieldRows.hasNext()) {
                     Row criteriaFieldRow = criteriaFieldRows.next();
                     JSONObject criteriaFieldJSONRow = new JSONObject();
                     criteriaFieldJSONRow.put("CRITERIA_FIELD_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_FIELD_ID")));
                     criteriaFieldJSONRow.put("FIELD_NAME", (String)criteriaFieldRow.get("FIELD_NAME"));
                     criteriaFieldJSONRow.put("DISPLAY_NAME", (String)criteriaFieldRow.get("DISPLAY_NAME"));
                     criteriaFieldJSONRow.put("ID_COLUMN", (Boolean)criteriaFieldRow.get("ID_COLUMN"));
                     criteriaFieldJSONRow.put("IS_SEARCHABLE", (Boolean)criteriaFieldRow.get("IS_SEARCHABLE"));
                     fieldJSON.put(criteriaFieldJSONRow);
                  }
               }
            } catch (DataAccessException var9) {
               LOGGER.log(Level.SEVERE, "Exception in getCriteriaComponentTableFields ", (Throwable)var9);
               throw BaseStatusCode.getBaseStatusCode(7429);
            } catch (JSONException var10) {
               LOGGER.log(Level.SEVERE, "Exception in getCriteriaComponentTableFields ", (Throwable)var10);
               throw BaseStatusCode.getBaseStatusCode(7427);
            }
         }
      }

      return fieldJSON;
   }

   public JSONObject getReportCriteriaFromProduct(JSONObject requestJSON, Long productID) throws BaseStatusCode {
      JSONObject reportCriteria = new JSONObject();
      JSONObject restApiResponse = null;
      boolean isAnalysisSupported = requestJSON.optBoolean("IS_ANALYSIS_SUPPORTED");
      if (ComplianceUtils.isProductIntegrated(productID) && ComplianceHandler.isFeatureSupportedByProduct(productID, true, false)) {
         Properties params = new Properties();

         try {
            this.addContainerRelatedData(requestJSON);
            if (requestJSON.has("LAYOUT_ID")) {
               Long layoutId = requestJSON.getLong("LAYOUT_ID");
               Criteria criteria = null;
               long tabId = requestJSON.optLong("TAB_ID");
               String criteriaTableName = null;
               if (requestJSON.has("TAB_ID") && tabId != 0L) {
                  criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
                  criteria = criteria.and(new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0));
                  criteriaTableName = "ComplianceTabs";
               }

               if (criteria == null) {
                  criteria = this.getCriteriaObjectFromRequest(requestJSON, layoutId);
               }

               if (criteria != null) {
                  if (!isAnalysisSupported) {
                     criteria = criteria.and(new Criteria(Column.getColumn("ComplianceReportGroup", "PRODUCT_ID"), productID, 0));
                     criteriaTableName = "ComplianceReportGroup";
                  }

                  SelectQuery selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
                  selectQuery.setCriteria(criteria);
                  DataObject criteriaDO = CommonUtil.getPersistence().get(selectQuery);
                  if (criteriaDO.containsTable(criteriaTableName)) {
                     Row criteriaRow = criteriaDO.getRow(criteriaTableName);
                     if (criteriaRow != null) {
                        String criteriaName = (String)criteriaRow.get("CRITERIA_NAME");
                        if (criteriaName != null) {
                           requestJSON.put("CRITERIA_NAME", criteriaName);
                        }
                     }
                  }
               }
            }

            if (ComplianceUtils.isProductRunning(productID)) {
               requestJSON.put("GET_CRITERIA", true);
               if (requestJSON.has("REST_API_REQUEST_PARAMETERS")) {
                  params.putAll((Properties)requestJSON.get("REST_API_REQUEST_PARAMETERS"));
               }

               params.put("request", URLEncoder.encode(requestJSON.toString()));

               try {
                  restApiResponse = ComplianceHandler.getComplianceData(productID, "GET_COMPLIANCE_DATA", requestJSON, params, null);
               } catch (Exception var17) {
                  LOGGER.log(Level.SEVERE, "Exception in getting compliance Data call", (Throwable)var17);
               }

               if (restApiResponse != null && restApiResponse.has("REPORT_CRITERIA")) {
                  reportCriteria = restApiResponse.getJSONObject("REPORT_CRITERIA");
                  if (reportCriteria.length() != 0) {
                     requestJSON.put("REPORT_CRITERIA", reportCriteria);
                  }

                  if (restApiResponse.has("OVERWRITE_CRITERIA")) {
                     reportCriteria.put("OVERWRITE_CRITERIA", restApiResponse.get("OVERWRITE_CRITERIA"));
                     reportCriteria.put("CRITERIA_NAME", restApiResponse.get("CRITERIA_NAME"));
                     reportCriteria.put("SELECTOR_DISPLAY_NAME", restApiResponse.get("SELECTOR_DISPLAY_NAME"));
                     reportCriteria.put("SOURCE_SELECTION", restApiResponse.get("SOURCE_SELECTION"));
                  }
               } else if (restApiResponse != null && restApiResponse.has("ERROR_CODE")) {
                  reportCriteria.put("ERROR_CODE", restApiResponse.get("ERROR_CODE").toString());
               } else {
                  reportCriteria.put("CRITERIA_NAME", requestJSON.optString("CRITERIA_NAME", ""));
               }
            } else {
               reportCriteria.put("IS_PRODUCT_RUNNING", false);
            }
         } catch (DataAccessException | JSONException var18) {
            LOGGER.log(Level.SEVERE, "Exception in getting ReportCriteriaFromProduct", (Throwable)var18);
            throw BaseStatusCode.getBaseStatusCode(65535);
         }
      } else {
         try {
            reportCriteria.put("IS_VERSION_UNSUPPORTED", true);
         } catch (JSONException var16) {
            LOGGER.log(Level.SEVERE, "Exception in getReportCriteriaFromProduct", (Throwable)var16);
         }
      }

      return reportCriteria;
   }

   private void updateReportCriteriaInDB(Long layoutId, String updateTableName, String updateColumnName, Long updateColumnValue, String reportCriteria) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn(updateTableName, "LAYOUT_ID"), layoutId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn(updateTableName, updateColumnName), updateColumnValue, 0));
      SelectQuery selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
      selectQuery.setCriteria(criteria);
      DataObject criteriaDO = CommonUtil.getPersistence().get(selectQuery);
      if (criteriaDO != null && criteriaDO.size(updateTableName) > 0) {
         Row criteriaRow = criteriaDO.getRow(updateTableName);
         criteriaRow.set("REPORT_CRITERIA", reportCriteria);
         criteriaDO.updateRow(criteriaRow);
      } else if (criteriaDO != null) {
         Row criteriaRow = new Row(updateTableName);
         criteriaRow.set("LAYOUT_ID", layoutId);
         criteriaRow.set(updateColumnName, updateColumnValue);
         criteriaRow.set("REPORT_CRITERIA", reportCriteria);
         criteriaDO.addRow(criteriaRow);
      }

      if (criteriaDO != null && criteriaDO.containsTable(updateTableName)) {
         CommonUtil.getPersistence().update(criteriaDO);
      }
   }

   private void addContainerRelatedData(JSONObject reqJSON) throws JSONException, DataAccessException {
      if (reqJSON.has("containerId")) {
         Long containerId = reqJSON.getLong("containerId");
         Criteria containerCriteria = new Criteria(Column.getColumn("ADSTabVsContainer", "CONTAINER_ID"), containerId, 0);
         if (reqJSON.has("LAYOUT_ID")) {
            containerCriteria = containerCriteria.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), reqJSON.getLong("LAYOUT_ID"), 0));
         }

         DataObject containerDO = ComplianceUtils.getReportDO(containerCriteria);
         if (containerDO != null && containerDO.containsTable("ADSTabVsContainer") && containerDO.containsTable("ADSLayout")) {
            Row layoutRow = containerDO.getRow("ADSLayout");
            Long layoutId = (Long)layoutRow.get("LAYOUT_ID");
            reqJSON.put("LAYOUT_ID", layoutId);
            Row tabRow = containerDO.getRow("ADSLayoutTabs");
            Long tabId = (Long)tabRow.get("TAB_ID");
            reqJSON.put("TAB_ID", tabId);
         }
      }
   }

   private Criteria getCriteriaObjectFromRequest(JSONObject reqJSON, Long layoutId) throws JSONException {
      Criteria criteria = null;
      if (reqJSON.has("COMPONENT_ID")) {
         Long componentId = reqJSON.getLong("COMPONENT_ID");
         if (componentId != null && componentId != 0L) {
            criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0));
         }
      } else if (reqJSON.has("REPORT_ID")) {
         Long reportId = reqJSON.getLong("REPORT_ID");
         if (reportId != null && reportId != 0L) {
            if (criteria != null) {
               criteria = criteria.and(new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportId, 0));
            } else {
               criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
               criteria = criteria.and(new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportId, 0));
            }
         }
      }

      return criteria;
   }
}
