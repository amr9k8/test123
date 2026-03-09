package com.manageengine.idmf.fw.conditionalaccess.configuration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPDataProviderInterface;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPFactors;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessPolicy;
import com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPDevicesAPI;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureUtil;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.util.expressionparser.BooleanExpressionParser;
import com.manageengine.idmf.fw.util.expressionparser.ast.Terminal;
import com.manageengine.idmf.fw.util.expressionparser.lexer.LexicalAnalyzer;
import com.manageengine.idmf.fw.util.expressionparser.lexer.Operator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPConfigAPI {
   private static CAPConfigAPI instance = null;
   private static final Logger LOGGER = Logger.getLogger(CAPConfigAPI.class.getName());

   public static synchronized CAPConfigAPI getInstance() {
      if (instance == null) {
         instance = new CAPConfigAPI();
      }

      return instance;
   }

   public JSONObject getAvailableFactors(JSONObject requestObject) {
      JSONArray data = new JSONArray();
      JSONObject availableFactors = CAPFactors.getAvailableFactors();
      List<Integer> factorIds = new ArrayList<>();
      Iterator<String> keys = availableFactors.keys();

      while (keys.hasNext()) {
         int factorId = Integer.parseInt(keys.next());
         JSONObject factorDetail = availableFactors.getJSONObject(String.valueOf(factorId));
         factorDetail.put("CONFIGURATION_DETAILS", CAPFactors.getInstance(factorId, null).getConfigurationDetails());
         factorIds.add(factorId);
      }

      Collections.sort(factorIds);

      for (Integer factorId : factorIds) {
         JSONObject factorDetails = new JSONObject();
         JSONObject attributes = availableFactors.getJSONObject(factorId.toString());
         attributes.remove("IMPL_CLASS");
         attributes.remove("FACTOR_NAME");
         factorDetails.put("attributes", attributes);
         factorDetails.put("id", factorId);
         factorDetails.put("type", IDMResources.ResourceType.CA_FACTORS_MODEL.getResType());
         data.put(factorDetails);
      }

      return new JSONObject().put("data", data);
   }

   public JSONObject getAvailableFeatures(JSONObject requestObject) {
      JSONArray data = new JSONArray();
      JSONArray features = CAPFeatureUtil.getAllFeatures();

      for (int i = 0; i < features.length(); i++) {
         JSONObject feature = new JSONObject();
         JSONObject attributes = features.optJSONObject(i);
         feature.put("attributes", attributes);
         feature.put("id", attributes.optInt("FEATURE_ID"));
         feature.put("type", IDMResources.ResourceType.CA_FEATURES_MODEL.getResType());
         data.put(feature);
      }

      return new JSONObject().put("data", data);
   }

   public JSONObject getAllPolicyDetails(JSONObject requestObject) throws Exception {
      JSONObject meta = new JSONObject();
      JSONArray responsePolicies = new JSONArray();
      JSONArray policies = CAPConfigHandler.getAvailablePolicies(requestObject, meta);

      for (int i = 0; i < policies.length(); i++) {
         JSONObject policyRef = policies.getJSONObject(i);
         JSONObject policy = new JSONObject();
         policy.put("attributes", policyRef);
         policy.put("id", policyRef.optString("POLICY_ID"));
         policy.put("type", IDMResources.ResourceType.CAP_MODEL.getResType());
         responsePolicies.put(policy);
      }

      CAPDataProviderInterface capDataProvider = IDMAPIFactory.getInstance().getCAPDataProvider();
      meta.put("IS_REORDER_ALLOWED", capDataProvider.isReorderAllowed() && CAPConfigHandler.showReorderInUI());
      meta.put("EXTENDED_REPORT_COLUMNS", capDataProvider.getExtendedReportColumns());
      meta.put("LICENSE_DETAILS", capDataProvider.getFeatureLicenseDetails());
      return new JSONObject().put("data", responsePolicies).put("meta", meta);
   }

   public JSONObject getAllPoliciesGeneralDetails(JSONObject requestObject) throws DataAccessException {
      JSONArray data = new JSONArray();
      JSONArray policies = CAPConfigHandler.getAllPoliciesGeneralDetails(requestObject);

      for (int i = 0; i < policies.length(); i++) {
         JSONObject feature = new JSONObject();
         JSONObject attributes = policies.getJSONObject(i);
         feature.put("attributes", attributes);
         feature.put("id", attributes.get("POLICY_ID"));
         feature.put("type", IDMResources.ResourceType.CAP_GENERAL_DETAILS.getResType());
         data.put(feature);
      }

      return new JSONObject().put("data", data);
   }

   public JSONObject getPolicyDetail(JSONObject requestObject) throws DataAccessException {
      try {
         JSONObject requestData = requestObject.optJSONObject("data");
         JSONObject responseData = new JSONObject();
         responseData.put("type", IDMResources.ResourceType.CAP_MODEL.getResType());
         if (requestData != null) {
            if (!IDMAPIFactory.getInstance().getCAPDataProvider().hasUpdatePermission(requestData.optInt("id"))) {
               throw new IDMException(IDMErrorCode.ACCESS_DENIED);
            }

            JSONObject policyDetail = CAPConfigHandler.getPolicyDetails(requestData.optInt("id"));
            responseData.put("attributes", policyDetail);
            responseData.put("id", policyDetail.optInt("POLICY_ID"));
         }

         return new JSONObject().put("data", responseData);
      } catch (IDMException var5) {
         this.setErrorInfo(requestObject, var5);
         return requestObject;
      }
   }

   public JSONObject updatePolicyDetail(JSONObject requestObject) throws Exception {
      try {
         JSONObject data = requestObject.optJSONObject("data");
         JSONObject responseObject = new JSONObject();
         int policyId = data != null ? data.optInt("id") : 0;
         if (policyId <= 0) {
            throw new IDMException(IDMErrorCode.INVALID_CAP_ID);
         } else {
            JSONObject attributes = data.optJSONObject("attributes");
            if (IDMAPIFactory.getInstance().getCAPDataProvider().hasUpdatePermission(policyId)
               && (
                  attributes == null
                     || !attributes.has(ConditionalAccessPolicy.UI_CONSTANTS.FACTORS.toString())
                     || IDMAPIFactory.getInstance().getCAPDataProvider().isAuthorizedForAccessDevice(attributes)
               )) {
               if (attributes != null) {
                  CAPConfigHandler.updatePolicyDetails(policyId, attributes);
               }

               JSONObject responseData = new JSONObject();
               responseData.put("attributes", CAPConfigHandler.getPolicyDetails(policyId));
               responseData.put("type", IDMResources.ResourceType.CAP_MODEL.getResType());
               responseData.put("id", policyId);
               responseObject.put("data", responseData);
               return responseObject;
            } else {
               throw new IDMException(IDMErrorCode.ACCESS_DENIED);
            }
         }
      } catch (IDMException var7) {
         this.setErrorInfo(requestObject, var7);
         return requestObject;
      }
   }

   public JSONObject reOrderPolicies(JSONObject requestObject) throws Exception {
      try {
         if (IDMAPIFactory.getInstance().getCAPDataProvider().isReorderAllowed()) {
            CAPConfigHandler.reOrderPolicies(requestObject.getJSONObject("POLICY_ID_VS_PRIORITY"));
         }

         return this.getAllPolicyDetails(requestObject);
      } catch (IDMException var3) {
         this.setErrorInfo(requestObject, var3);
         return requestObject;
      }
   }

   public JSONObject createNewPolicy(JSONObject requestObject) throws Exception {
      try {
         JSONObject data = requestObject.optJSONObject("data");
         JSONObject responseObject = new JSONObject();
         JSONObject attributes = data.optJSONObject("attributes");
         if (attributes != null
            && attributes.has(ConditionalAccessPolicy.UI_CONSTANTS.FACTORS.toString())
            && IDMAPIFactory.getInstance().getCAPDataProvider().isAuthorizedForAccessDevice(attributes)) {
            Integer policyId = CAPConfigHandler.createPolicy(attributes);
            JSONObject responseData = new JSONObject();
            responseData.put("attributes", CAPConfigHandler.getPolicyDetails(policyId));
            responseData.put("type", IDMResources.ResourceType.CAP_MODEL.getResType());
            responseData.put("id", policyId);
            responseObject.put("data", responseData);
            return responseObject;
         } else {
            throw new IDMException(IDMErrorCode.ACCESS_DENIED);
         }
      } catch (IDMException var7) {
         this.setErrorInfo(requestObject, var7);
         return requestObject;
      }
   }

   public JSONObject deletePolicy(JSONObject requestObject) throws Exception {
      try {
         JSONObject data = requestObject.optJSONObject("data");
         JSONObject responseObject = new JSONObject();
         int policyId = data != null ? data.optInt("id") : 0;
         if (policyId > 0) {
            if (!IDMAPIFactory.getInstance().getCAPDataProvider().hasUpdatePermission(policyId)) {
               throw new IDMException(IDMErrorCode.ACCESS_DENIED);
            } else {
               CAPConfigHandler.deletePolicy(policyId);
               return responseObject;
            }
         } else {
            throw new IDMException(IDMErrorCode.INVALID_CAP_ID);
         }
      } catch (IDMException var5) {
         this.setErrorInfo(requestObject, var5);
         return requestObject;
      }
   }

   public JSONObject validatePattern(JSONObject requestObject) {
      JSONObject responseObject = new JSONObject();

      try {
         String criteriaPattern = requestObject.optString("INFIX_NOTATION");
         JSONArray enabledFactors = requestObject.optJSONArray("ALLOWED_FACTORS");
         if (criteriaPattern.trim().isEmpty()) {
            throw new IDMException(IDMErrorCode.INVALID_EXPRESSION);
         } else {
            List<String> allowedWordChars = null;
            if (enabledFactors != null) {
               allowedWordChars = new ArrayList<>();

               for (int i = 0; i < enabledFactors.length(); i++) {
                  allowedWordChars.add(enabledFactors.optString(i));
               }
            }

            LexicalAnalyzer lexer = LexicalAnalyzer.getLexer(criteriaPattern, allowedWordChars);
            BooleanExpressionParser parser = new BooleanExpressionParser(lexer);
            parser.build();
            return responseObject.put("INFIX_NOTATION", parser.infix(" "));
         }
      } catch (IDMException var8) {
         this.setErrorInfo(requestObject, var8);
         return requestObject;
      }
   }

   public JSONObject removePatternFactor(JSONObject requestObject) {
      JSONObject responseObject = new JSONObject();

      try {
         String criteriaPattern = requestObject.optString("INFIX_NOTATION");
         int factorId = requestObject.optInt("FACTOR_ID");
         LexicalAnalyzer lexer = LexicalAnalyzer.getLexer(criteriaPattern, null);
         BooleanExpressionParser parser = new BooleanExpressionParser(lexer);
         parser.build();
         parser.removeTerminal(new Terminal(Integer.toString(factorId)));
         responseObject.put("INFIX_NOTATION", parser.infix(" "));
         return responseObject;
      } catch (IDMException var7) {
         this.setErrorInfo(requestObject, var7);
         return requestObject;
      }
   }

   public JSONObject addPatternFactor(JSONObject requestObject) {
      JSONObject responseObject = new JSONObject();

      try {
         String criteriaPattern = requestObject.optString("INFIX_NOTATION").trim();
         int factorId = requestObject.optInt("FACTOR_ID");
         if (!criteriaPattern.isEmpty()) {
            LexicalAnalyzer lexer = LexicalAnalyzer.getLexer(criteriaPattern, null);
            BooleanExpressionParser parser = new BooleanExpressionParser(lexer);
            parser.build();
            if (!parser.isTerminalExists(Integer.toString(factorId))) {
               parser.addTerminal(Integer.toString(factorId), Operator.AND);
            }

            responseObject.put("INFIX_NOTATION", parser.infix(" "));
         } else {
            responseObject.put("INFIX_NOTATION", Integer.toString(factorId));
         }

         return responseObject;
      } catch (IDMException var7) {
         this.setErrorInfo(requestObject, var7);
         return requestObject;
      } catch (Exception var8) {
         this.setErrorInfo(requestObject, new IDMException(IDMErrorCode.INVALID_EXPRESSION));
         return requestObject;
      }
   }

   public JSONObject getAllDevices(JSONObject requestObject) {
      CAPDevicesAPI devicesAPI = IDMAPIFactory.getInstance().getCAPDevicesAPI();
      JSONObject responseObject = new JSONObject();
      responseObject.put("REPORT_DETAILS", devicesAPI.getDevicesReportData(requestObject.optString("SELECTED_DIRECTORY"), requestObject));
      return responseObject;
   }

   public JSONObject getDevicesViewData(JSONObject requestObject) {
      CAPDevicesAPI devicesAPI = IDMAPIFactory.getInstance().getCAPDevicesAPI();
      JSONObject responseObject = new JSONObject();
      responseObject.put("REPORT_VIEW_DATA", devicesAPI.getDevicesViewData());
      return responseObject;
   }

   private void setErrorInfo(JSONObject responseObject, IDMException error) {
      JSONArray errorsArray = new JSONArray();

      try {
         errorsArray.put(JSONAPIUtil.getErrorObject(error.getErrorCode().getI18nMsg()));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setErrorInfo:: " + var5.getMessage(), (Throwable)var5);
      }

      responseObject.put("errors", errorsArray);
   }

   public static boolean testConnection() throws Exception {
      try {
         CreatorV2API creatorV2API = new CreatorV2API("ZA_THREAT_INFO");
         String viewLink = "Form_Report";
         JSONObject records = creatorV2API.viewRecords(viewLink, null);
         String resp = records.optString("RESPONSE_CODE");
         if (resp.equalsIgnoreCase("200")) {
            return true;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while testing connection ::", var4.getMessage());
      }

      return false;
   }

   public static Long getFactorID(String factorName) throws Exception {
      Long factorId = 0L;

      try {
         Criteria factorCriteria = new Criteria(Column.getColumn("IDMFConditionalAccessFactors", "FACTOR_NAME"), factorName, 0);
         DataObject factorIdObj = CommonUtil.getCachedPersistence().get("IDMFConditionalAccessFactors", factorCriteria);
         if (!factorIdObj.isEmpty()) {
            Row factorIdObjRow = factorIdObj.getFirstRow("IDMFConditionalAccessFactors");
            factorId = (long)((Integer)factorIdObjRow.get("FACTOR_ID")).intValue();
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting factor id of condtional access :: " + var5.getMessage(), (Throwable)var5);
      }

      return factorId;
   }
}
