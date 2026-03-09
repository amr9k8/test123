package com.manageengine.adssp.server.configuration.layout;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.LayoutHandler;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.usermanagement.UserMgmtUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class SULayoutHandler {
   private static Logger logger = Logger.getLogger("serverout");
   public static final int TEXT_BOX = 1;
   public static final int TEXT_AREA = 2;
   public static final int DROP_DOWN = 3;
   public static final int CHECK_BOX = 4;
   public static final int RADIO_BUTTON = 5;
   public static final int BUILD_IN = 6;
   public static final int PHOTO_UPLOAD_ATTRIB = 1956;
   public static final int UPDATE_JPEG_ATTRIB = 1957;
   public static final int FORCE_UPDATE = 1958;
   public static final int READ_ONLY_LAYOUT = 1959;
   public static final int SHOW_REPORTING_TO = 1960;
   public static final int SHOW_DIRECT_REPORTS = 1961;
   public static final int EMAIL_VALIDATION = 2;
   public static final int MOBILE_NUM_VALIDATION = 4;
   public static final int NUMBER_VALIDATION = 8;
   public static final int LETTER_VALIDATION = 16;
   public static final String SU_LAYOUT_TABLE = "SULayout";
   public static final String SU_SECTIONS_TABLE = "SUSections";
   public static final String POLICY_SU_LAYOUT_TABLE = "PolicySULayout";
   public static final String SU_FIELDS_TABLE = "SUFields";
   public static final String SU_FIELDS_VS_DOMAIN_MAPPING = "SUFieldVsDomainMapping";
   public static final String SU_FIELD_SEARCH_CONTAINERS = "SUFieldSearchContainers";
   public static final String POLICY_VS_SUL_TABLE = "PolicySULayout";
   public static final String SU_NON_CUSTOM_FIELDS = "SUNonCustomFields";
   public static final String SU_PHOTO_UPLOAD_CONFIG = "SUPhotoUploadConfig";
   public static final String LAYOUT_ID = "LAYOUT_ID";
   public static final String LAYOUT_NAME = "LAYOUT_NAME";
   public static final String CREATED_TIME = "CREATED_TIME";
   public static final String MODIFIED_TIME = "MODIFIED_TIME";
   public static final String ATTRIB_ACTION_ID = "ATTRIB_ACTION_ID";
   public static final String ATTRIB_ACTION_NAME = "ATTRIB_ACTION_NAME";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String SIZE = "SIZE";
   public static final String WIDTH = "WIDTH";
   public static final String HEIGHT = "HEIGHT";
   public static final String EXTENSIONS = "EXTENSIONS";
   public static final Integer GROUP_OBJECT_TYPE_ID = 1;
   public static final Integer USER_OBJECT_TYPE_ID = 2;
   public static final Integer OU_OBJECT_TYPE_ID = 3;
   public static final Integer COMPUTER_OBJECT_TYPE_ID = 4;
   public static final Integer DOMAIN_OBJECT_TYPE_ID = 5;
   public static final String SECTION_NAME = "SECTION_NAME";
   public static final String SECTION_SEQ = "SECTION_SEQ";
   public static final String SECTION_ID = "SECTION_ID";
   public static final String FIELD_ID = "FIELD_ID";
   public static final String ATTRIB_SEQ = "ATTRIB_SEQ";
   public static final String POSITION = "POSITION";
   public static final String ATTRIB_DISPLAY_TEXT = "ATTRIB_DISPLAY_TEXT";
   public static final String DEFAULT_VALUE = "DEFAULT_VALUE";
   public static final String ISMANDATORY = "ISMANDATORY";
   public static final String ISREADONLY = "ISREADONLY";
   public static final String MINLEN = "MINLEN";
   public static final String MAXLEN = "MAXLEN";
   public static final String HELPTEXT = "HELPTEXT";
   public static final String VALIDATION_FLAG = "VALIDATION_FLAG";
   public static final String PHONE_FORMAT = "PHONE_FORMAT";
   public static final int MANAGER_FIELD = 1213;
   public static final int COUNTRY_FIELD = 1219;
   public static final int CUSTOM_ATT_STARTS = 1350;
   public static final int CUSTOM_ATT_ENDS = 1400;
   public static final List<String> SUFIELDS_REQUIRED_COLUMNS = Arrays.asList(
      "ATTRIB_ACTION_ID",
      "FIELD_ID",
      "ATTRIB_SEQ",
      "POSITION",
      "ATTRIB_DISPLAY_TEXT",
      "DEFAULT_VALUE",
      "ISMANDATORY",
      "ISREADONLY",
      "MINLEN",
      "MAXLEN",
      "HELPTEXT",
      "VALIDATION_FLAG",
      "PHONE_FORMAT"
   );

   public static Long getLayoutID(Long policyId) {
      try {
         Criteria lC = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyId, 0);
         Object layoutId = DBUtil.getColumnValue("PolicySULayout", "LAYOUT_ID", lC, PersistenceFactory.SSPPersistenceBean.Cached);
         if (layoutId != null) {
            return (Long)layoutId;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the getLayoutID ::" + var3.getMessage(), (Throwable)var3);
      }

      return 0L;
   }

   public static JSONObject getLayoutDetails(JSONObject layoutProps, ADSSPResourceBundle rb) {
      JSONObject layoutDetails = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getLoginId() : (Long)layoutProps.get("LOGIN_ID");
         Long layoutID = layoutProps.optLong("LAYOUT_ID");
         boolean adminView = layoutProps.optBoolean("ADMIN_VIEW");
         Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
         ArrayList actionList = new ArrayList();
         ArrayList mandatoryAttribs = new ArrayList();
         DataObject aNameObj = DBUtil.getPersistence().get("ADSMAttributeDetails", (Criteria)null);
         String layoutName = "";
         String layoutNameKey = "";
         Criteria lC = new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutID, 0);
         SelectQueryImpl sq = new SelectQueryImpl(new Table("SULayout"));
         sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("SUSections"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("SUNonCustomFields"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("SUPhotoUploadConfig"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SUSections"), Table.getTable("SUDropDownVals"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SUSections"), Table.getTable("SUCheckBoxVals"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SUSections"), Table.getTable("SURadioButVals"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SUSections"), Table.getTable("SUFields"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SUFields"), Table.getTable("SUFieldVsDomainMapping"), new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 1));
         sq.addJoin(
            new Join(
               Table.getTable("SUFieldVsDomainMapping"), Table.getTable("SUFieldSearchContainers"), new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 1
            )
         );
         sq.addJoin(
            new Join(Table.getTable("SUFieldSearchContainers"), Table.getTable("ADSMOUDetails"), new String[]{"OBJECT_VALUE"}, new String[]{"OBJECT_GUID"}, 1)
         );

         for (String domainName : PolicyHandler.getSUDomains()) {
            String grpTable = DomainUtil.getDomainGroupTableName(domainName);
            sq.addJoin(
               new Join(Table.getTable("SUFieldSearchContainers"), Table.getTable(grpTable), new String[]{"OBJECT_VALUE"}, new String[]{"OBJECT_GUID"}, 1)
            );
         }

         sq.setCriteria(lC);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SUSections", "SECTION_SEQ"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("SUFields", "ATTRIB_SEQ"), true));
         DataObject lObj = DBUtil.getPersistence().get(sq);
         if (!lObj.isEmpty()) {
            Row r = lObj.getFirstRow("SULayout");
            layoutName = rb.getString((String)r.get("LAYOUT_NAME"));
            layoutNameKey = (String)r.get("LAYOUT_NAME");
            JSONArray sIdArr = new JSONArray();
            JSONArray groups = new JSONArray();
            JSONArray fields = new JSONArray();
            Iterator sIt = lObj.getRows("SUSections");

            while (sIt.hasNext()) {
               JSONObject sN = new JSONObject();
               Row sR = (Row)sIt.next();
               sN.put("SECTION_NAME", rb.getString((String)sR.get("SECTION_NAME")));
               sN.put("SECTION_NAME_KEY", (String)sR.get("SECTION_NAME"));
               sN.put("SECTION_SEQ", sR.get("SECTION_SEQ"));
               sIdArr.put(((Long)sR.get("SECTION_SEQ")).toString());
               groups.put(sN);
               Criteria fC = new Criteria(Column.getColumn("SUFields", "SECTION_ID"), sR.get("SECTION_ID"), 0);
               JSONArray fieldsArray = new JSONArray();
               Iterator fIt = lObj.getRows("SUFields", fC);

               while (fIt.hasNext()) {
                  Row fR = (Row)fIt.next();
                  List cL = fR.getColumns();
                  actionList.add(fR.get("ATTRIB_ACTION_ID"));
                  if ((Boolean)fR.get("ISMANDATORY")) {
                     mandatoryAttribs.add(fR.get("ATTRIB_ACTION_ID"));
                  }

                  JSONObject fA = new JSONObject();

                  for (int i = 0; i < cL.size(); i++) {
                     if (cL.get(i).equals("ATTRIB_DISPLAY_TEXT")) {
                        fA.put((String)cL.get(i), rb.getString((String)fR.get((String)cL.get(i))));
                        fA.put("ATTRIB_TXT_KEY", fR.get((String)cL.get(i)));
                     } else if (cL.get(i).equals("VALIDATION_FLAG")) {
                        int validationFlag = new Integer(((Long)fR.get((String)cL.get(i))).toString());
                        fA.put((String)cL.get(i), getValidationFlag(validationFlag));
                     } else if (cL.get(i).equals("HELPTEXT")) {
                        String helpTextVal = (String)fR.get((String)cL.get(i));
                        helpTextVal = helpTextVal.replaceAll("\n", "<br>");
                        fA.put((String)cL.get(i), helpTextVal);
                     } else {
                        fA.put((String)cL.get(i), fR.get((String)cL.get(i)));
                     }

                     if ((Long)fR.get("ATTRIB_ACTION_ID") == 1213L && "DEFAULT_VALUE".equals(cL.get(i))) {
                        String managerDN = (String)fR.get("DEFAULT_VALUE");
                        String managerText = "";

                        try {
                           if (managerDN != null && managerDN.indexOf("DC=") != -1) {
                              String getDNCfromManagerDN = managerDN.substring(managerDN.indexOf("DC="));
                              String dName = DomainHandler.getDomainName(getDNCfromManagerDN);
                              if (dName != null) {
                                 Hashtable queryData = new Hashtable();
                                 queryData.put("SEARCH_STRING", managerDN);
                                 queryData.put("SEARCH_COLUMNS", new String[]{"DN_STRING"});
                                 queryData.put("DOMAIN_NAME", dName);
                                 ArrayList objectList = UserUtil.getUsersList(queryData);
                                 if (!objectList.isEmpty()) {
                                    Properties userProp = (Properties)objectList.get(0);
                                    managerText = (String)userProp.get("SAM_ACCOUNT_NAME");
                                 }
                              }
                           }
                        } catch (Exception var55) {
                           logger.log(Level.SEVERE, ":: Exception in the getLayoutDetails ::" + var55.getMessage(), (Throwable)var55);
                        }

                        fA.put("DEFAULT_MANAGER_TEXT", managerText);
                        JSONObject managerContainers = new JSONObject();
                        Criteria domainCrit = null;
                        if (loginId != null && !ADSSPRoleHandler.isADSSPUser(loginId)) {
                           if (adminView) {
                              domainCrit = new Criteria(
                                 Column.getColumn("SUFieldVsDomainMapping", "DOMAIN_NAME"), DomainHandler.getDomainName(loginId), 0, false
                              );
                           } else {
                              String rootDomainNamingcontext = DomainHandler.getDomainData(
                                 "DOMAIN_NAME", DomainHandler.getDomainName(loginId), "ROOT_DOMAIN_NAMING_CONTEXT"
                              );

                              for (Properties domainProp : DomainHandler.getForestDomains(rootDomainNamingcontext, loginId)) {
                                 String domName = domainProp.get("DOMAIN_NAME").toString();
                                 if (domainCrit == null) {
                                    domainCrit = new Criteria(Column.getColumn("SUFieldVsDomainMapping", "DOMAIN_NAME"), domName, 0, false);
                                 } else {
                                    domainCrit = domainCrit.or(new Criteria(Column.getColumn("SUFieldVsDomainMapping", "DOMAIN_NAME"), domName, 0, false));
                                 }
                              }
                           }
                        }

                        Iterator cItr = lObj.getRows("SUFieldVsDomainMapping", domainCrit);

                        while (cItr.hasNext()) {
                           JSONObject containers = new JSONObject();
                           new JSONArray();
                           Row cRow = (Row)cItr.next();
                           String domName = (String)cRow.get("DOMAIN_NAME");
                           String grpTable = DomainUtil.getDomainGroupTableName(domName);
                           Long configId = (Long)cRow.get("CONFIG_ID");
                           Criteria c = new Criteria(Column.getColumn("SUFieldSearchContainers", "CONFIG_ID"), configId, 0);
                           Criteria ouCrit = new Criteria(Column.getColumn("SUFieldSearchContainers", "OBJECT_TYPE_ID"), OU_OBJECT_TYPE_ID, 0);
                           Criteria grpCrit = new Criteria(Column.getColumn("SUFieldSearchContainers", "OBJECT_TYPE_ID"), GROUP_OBJECT_TYPE_ID, 0);
                           Criteria domCrit = new Criteria(Column.getColumn("SUFieldSearchContainers", "OBJECT_TYPE_ID"), DOMAIN_OBJECT_TYPE_ID, 0);
                           ArrayList<String> ouGuids = new ArrayList<>();
                           ArrayList<String> grpGuids = new ArrayList<>();
                           JSONArray contDetails = new JSONArray();
                           Iterator itr = lObj.getRows("SUFieldSearchContainers", c.and(ouCrit));

                           while (itr.hasNext()) {
                              JSONObject cont = new JSONObject();
                              Row contRow = (Row)itr.next();
                              String objGuid = (String)contRow.get("OBJECT_VALUE");
                              ouGuids.add(objGuid);
                              Criteria guidCrit = new Criteria(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"), objGuid, 0, false);
                              if (lObj.getRow("ADSMOUDetails", guidCrit) != null) {
                                 Row ouRow = lObj.getRow("ADSMOUDetails", guidCrit);
                                 cont.put("OBJECT_CLASS", "ou");
                                 cont.put("OBJECT_GUID", objGuid);
                                 cont.put("OBJECT_NAME", ouRow.get("NAME"));
                                 contDetails.put(cont);
                              }
                           }

                           itr = lObj.getRows("SUFieldSearchContainers", c.and(grpCrit));

                           while (itr.hasNext()) {
                              JSONObject cont = new JSONObject();
                              Row contRow = (Row)itr.next();
                              String objGuid = (String)contRow.get("OBJECT_VALUE");
                              grpGuids.add(objGuid);
                              Criteria guidCrit = new Criteria(Column.getColumn(grpTable, "OBJECT_GUID"), objGuid, 0, false);
                              if (lObj.getRow(grpTable, guidCrit) != null) {
                                 Row ouRow = lObj.getRow(grpTable, guidCrit);
                                 cont.put("OBJECT_CLASS", "group");
                                 cont.put("OBJECT_GUID", objGuid);
                                 cont.put("OBJECT_NAME", ouRow.get("DISPLAY_NAME"));
                                 contDetails.put(cont);
                              }
                           }

                           itr = lObj.getRows("SUFieldSearchContainers", c.and(domCrit));
                           JSONArray domDetails = new JSONArray();
                           if (itr.hasNext()) {
                              Row contRow = (Row)itr.next();
                              String domainName = (String)contRow.get("OBJECT_VALUE");
                              domDetails.put(domainName);
                              JSONObject cont = new JSONObject();
                              cont.put("OBJECT_CLASS", "domain");
                              cont.put("OBJECT_GUID", domainName);
                              cont.put("OBJECT_NAME", domainName);
                              contDetails.put(cont);
                           }

                           if (domDetails.length() > 0) {
                              containers.put(DOMAIN_OBJECT_TYPE_ID.toString(), domDetails);
                           }

                           ArrayList requiredColumns = new ArrayList();
                           requiredColumns.add("DISTINGUISHED_NAME");
                           requiredColumns.add("OBJECT_GUID");
                           String[] ouGuidsStrArray = ouGuids.toArray(new String[ouGuids.size()]);
                           JSONArray ouProp = OUUtil.getOUProp(domName, "OBJECT_GUID", ouGuidsStrArray, requiredColumns, 1L);
                           containers.put(OU_OBJECT_TYPE_ID.toString(), ouProp);
                           containers.put(GROUP_OBJECT_TYPE_ID.toString(), grpGuids);
                           containers.put("CONTAINER_DETAILS", contDetails);
                           managerContainers.put(domName, containers);
                        }

                        fA.put("MANAGER_CONTAINERS", managerContainers);
                     }

                     if (cL.get(i).equals("ATTRIB_ACTION_ID")) {
                        Criteria aNC = new Criteria(Column.getColumn("ADSMAttributeDetails", "MODIFY_ID"), fR.get((String)cL.get(i)), 0);
                        Row aNR = aNameObj.getRow("ADSMAttributeDetails", aNC);
                        fA.put("ATTRIB_ACTION_NAME", rb.getString((String)aNR.get("ATTRIB_COLUMN_NAME")));
                        fA.put("ATTRIB_DATA_HANDLER_TYPE", aNR.get("DATA_HANDLER_TYPE"));
                        Integer attribId = (Integer)aNR.get("ATTRIB_ID");
                        if (attribId > 1500 && attribId <= 2000) {
                           String ldapName = (String)aNR.get("ATTRIB_LDAP_NAME");
                           String dataType = (String)customAttribDataTypeMap.get(ldapName.toLowerCase());
                           fA.put("ATTRIB_DATA_TYPE", dataType);
                           fA.put("ATTRIB_LDAP_NAME", ldapName);
                        }
                     }
                  }

                  Long fId = (Long)fR.get("FIELD_ID");
                  if (fId == 3L || fId == 4L || fId == 5L) {
                     JSONArray mulVal = new JSONArray();
                     String tN = "SUDropDownVals";
                     if (fId == 4L) {
                        tN = "SUCheckBoxVals";
                     } else if (fId == 5L) {
                        tN = "SURadioButVals";
                     }

                     Criteria mVC = new Criteria(Column.getColumn(tN, "ATTRIB_ACTION_ID"), fR.get("ATTRIB_ACTION_ID"), 0);
                     mVC = mVC.and(Column.getColumn(tN, "SECTION_ID"), sR.get("SECTION_ID"), 0);
                     lObj.sortRows(tN, new SortColumn[]{new SortColumn(Column.getColumn(tN, "UNIQUE_ID"), true)});
                     Iterator mVIt = lObj.getRows(tN, mVC);

                     while (mVIt.hasNext()) {
                        Row mVR = (Row)mVIt.next();
                        String orgVal = (String)mVR.get("ORIGINAL_VAL");
                        String disVal = (String)mVR.get("DISPLAY_VAL");
                        Boolean selected = (Boolean)mVR.get("ISSELECTED");
                        JSONObject vals = new JSONObject();
                        vals.put("ORIGINAL_VAL", orgVal);
                        vals.put("DISPLAY_VAL", disVal);
                        vals.put("ISSELECTED", selected);
                        mulVal.put(vals);
                     }

                     fA.put(tN, mulVal);
                  }

                  if (fId == 6L && (Long)fR.get("ATTRIB_ACTION_ID") == 1219L) {
                     List countryList = UserMgmtUtil.getCountriesList();
                     countryList.remove(0);
                     fA.put("COUNTRY_LIST", countryList);
                  }

                  int attribSeq = fA.optInt("ATTRIB_SEQ");
                  if (attribSeq > 0) {
                     if (fieldsArray.opt(--attribSeq) == null) {
                        fieldsArray.put(attribSeq, new JSONArray());
                     }

                     fieldsArray.getJSONArray(attribSeq).put(fA);
                  }
               }

               fields.put(fieldsArray);
            }

            JSONObject nonCustomFields = new JSONObject();
            if (lObj.containsTable("SUNonCustomFields")) {
               Iterator fIt = lObj.getRows("SUNonCustomFields");

               while (fIt.hasNext()) {
                  Row fRx = (Row)fIt.next();
                  nonCustomFields.put(((Long)fRx.get("ATTRIB_ACTION_ID")).toString(), fRx.get("IS_ENABLED"));
               }
            } else {
               nonCustomFields.put("EMPTY_ELEMENT", "TO_AVOID_NULLABLE_JSON");
            }

            JSONObject photoUploadConfig = new JSONObject();
            if (lObj.containsTable("SUPhotoUploadConfig")) {
               Iterator fIt = lObj.getRows("SUPhotoUploadConfig");

               while (fIt.hasNext()) {
                  Row fRx = (Row)fIt.next();
                  photoUploadConfig.put("SIZE", fRx.get("SIZE"));
                  photoUploadConfig.put("WIDTH", fRx.get("WIDTH"));
                  photoUploadConfig.put("HEIGHT", fRx.get("HEIGHT"));
                  photoUploadConfig.put("EXTENSIONS", fRx.get("EXTENSIONS"));
               }
            } else {
               photoUploadConfig.put("EMPTY_ELEMENT", "TO_AVOID_NULLABLE_JSON");
            }

            if (!actionList.contains(1205L)) {
               actionList.add(1205L);
            }

            if (!actionList.contains(1211L)) {
               actionList.add(1211L);
            }

            if (!actionList.contains(1210L)) {
               actionList.add(1210L);
            }

            if (!actionList.contains(1213L)) {
               actionList.add(1213L);
            }

            layoutDetails.put("layoutName", layoutName);
            layoutDetails.put("layoutNameKey", layoutNameKey);
            layoutDetails.put("seqIds", sIdArr);
            layoutDetails.put("groups", groups);
            layoutDetails.put("fields", fields);
            layoutDetails.put("actionList", actionList);
            layoutDetails.put("mandatoryAttribs", mandatoryAttribs);
            layoutDetails.put("nonCustomFields", nonCustomFields);
            layoutDetails.put("photoUploadConfig", photoUploadConfig);
            layoutDetails.put("rules", ModificationRuleHandler.getLayoutRules(layoutID, adminView, rb));
            if (!adminView) {
               layoutDetails.put("layoutFields", getLayoutFields(fields));
            }
         }
      } catch (Exception var56) {
         logger.log(Level.SEVERE, ":: Exception in the getLayoutDetails ::" + var56.getMessage(), (Throwable)var56);
      }

      return layoutDetails;
   }

   public static JSONObject getLayoutFields(JSONArray fields) {
      JSONObject layoutFields = new JSONObject();

      for (int fieldsIndex = 0; fieldsIndex < fields.length(); fieldsIndex++) {
         JSONArray groups = fields.getJSONArray(fieldsIndex);

         for (int groupsIndex = 0; groupsIndex < groups.length(); groupsIndex++) {
            JSONArray sections = groups.getJSONArray(groupsIndex);

            for (int sectionIndex = 0; sectionIndex < sections.length(); sectionIndex++) {
               JSONObject field = sections.getJSONObject(sectionIndex);
               layoutFields.put(field.optString("ATTRIB_ACTION_ID"), field);
            }
         }
      }

      return layoutFields;
   }

   public static int getValidationFlag(int validationFlag) {
      for (int flag : Arrays.asList(4, 2, 8, 16)) {
         if ((flag & validationFlag) == flag) {
            return flag;
         }
      }

      return 0;
   }

   public static boolean isManagerSearchAllowed(Long layoutID) {
      boolean isManagerSearchAllowed = false;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(new Table("SUSections"));
         sq.addJoin(new Join(Table.getTable("SUSections"), Table.getTable("SUFields"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 1));
         Criteria crit = new Criteria(Column.getColumn("SUSections", "LAYOUT_ID"), layoutID, 0);
         crit = crit.and(new Criteria(Column.getColumn("SUFields", "ATTRIB_ACTION_ID"), 1213L, 0));
         crit = crit.and(new Criteria(Column.getColumn("SUFields", "FIELD_ID"), 6L, 0));
         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         DataObject obj = DBUtil.getPersistenceLite().get(sq);
         if (!obj.isEmpty()) {
            isManagerSearchAllowed = true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the isManagerSearchAllowed ::" + var5.getMessage(), (Throwable)var5);
      }

      return isManagerSearchAllowed;
   }

   public static JSONObject getLayoutsGeneralDetails() throws Exception {
      JSONArray layoutDetails = new JSONArray();
      JSONObject policyVsLayoutDetails = new JSONObject();
      SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SULayout"));
      sq.addSortColumn(new SortColumn(Column.getColumn("SULayout", "LAYOUT_ID"), true));
      sq.addSelectColumn(new Column(null, "*"));
      sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("PolicySULayout"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
      DataObject obj = DBUtil.getPersistenceLite().get(sq);
      Iterator it = obj.getRows("SULayout");

      while (it.hasNext()) {
         JSONObject layoutObject = new JSONObject();
         Row r = (Row)it.next();
         Long layoutId = (Long)r.get("LAYOUT_ID");
         layoutObject.put("LAYOUT_ID", layoutId);
         layoutObject.put("LAYOUT_NAME", r.get("LAYOUT_NAME"));
         layoutObject.put("CREATED_TIME", r.get("CREATED_TIME"));
         layoutObject.put("MODIFIED_TIME", r.get("MODIFIED_TIME"));
         Criteria crit = new Criteria(Column.getColumn("PolicySULayout", "LAYOUT_ID"), layoutId, 0);
         StringBuilder policiesTxt = new StringBuilder();
         Iterator itr = obj.getRows("PolicySULayout", crit);

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            Long policyId = (Long)row.get("POLICY_ID");
            String policyName = PolicyHandler.getPolicyName(policyId);
            policiesTxt.append(policyName);
            if (itr.hasNext()) {
               policiesTxt.append(",");
            }

            policyVsLayoutDetails.put(policyId.toString(), layoutId.toString());
         }

         layoutObject.put("APPLIED_POLICIES", policiesTxt);
         layoutDetails.put(layoutObject);
      }

      JSONObject returnObject = new JSONObject();
      returnObject.put("ALL_LAYOUTS", layoutDetails);
      returnObject.put("POLICY_VS_LAYOUT", policyVsLayoutDetails);
      return returnObject;
   }

   public static void deleteLayout(Long layoutID) throws Exception {
      Criteria c = new Criteria(Column.getColumn("PolicySULayout", "LAYOUT_ID"), layoutID, 0);
      DataObject obj = DBUtil.getPersistence().get("PolicySULayout", c);
      if (obj.isEmpty()) {
         ModificationRuleHandler.deleteModificationRules(layoutID);
         DBUtil.delete("SULayout", "LAYOUT_ID", layoutID, 0);
      } else {
         throw new ADSSPException("Unable to delete. This layout is assigned to a policy/policies. Layout ID:" + layoutID);
      }
   }

   public static JSONObject getAdvanceLayoutDetails(Long layoutID) {
      JSONObject advancedLayoutDetails = new JSONObject();

      try {
         JSONObject nonCustomFields = new JSONObject();
         Criteria nCFC = new Criteria(Column.getColumn("SUNonCustomFields", "LAYOUT_ID"), layoutID, 0);
         DataObject nCFObj = DBUtil.getPersistence().get("SUNonCustomFields", nCFC);
         if (!nCFObj.isEmpty()) {
            Iterator fIt = nCFObj.getRows("SUNonCustomFields");

            while (fIt.hasNext()) {
               Row fR = (Row)fIt.next();
               nonCustomFields.put(fR.get("ATTRIB_ACTION_ID").toString(), fR.get("IS_ENABLED"));
            }
         }

         JSONObject photoUploadConfig = new JSONObject();
         Criteria pUCC = new Criteria(Column.getColumn("SUPhotoUploadConfig", "LAYOUT_ID"), layoutID, 0);
         DataObject pUCObj = DBUtil.getPersistence().get("SUPhotoUploadConfig", pUCC);
         if (!pUCObj.isEmpty()) {
            Iterator fIt = pUCObj.getRows("SUPhotoUploadConfig");

            while (fIt.hasNext()) {
               Row fR = (Row)fIt.next();
               photoUploadConfig.put("SIZE", fR.get("SIZE"));
               photoUploadConfig.put("WIDTH", fR.get("WIDTH"));
               photoUploadConfig.put("HEIGHT", fR.get("HEIGHT"));
               photoUploadConfig.put("EXTENSIONS", fR.get("EXTENSIONS"));
            }
         }

         advancedLayoutDetails.put("NON_CUSTOM_FIELDS", nonCustomFields);
         advancedLayoutDetails.put("PHOTO_UPLOAD_CONFIG", photoUploadConfig);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the getLayoutsGeneralDetails ::" + var10.getMessage(), (Throwable)var10);
      }

      return advancedLayoutDetails;
   }

   public static void setAdvanceLayoutDetails(Long layoutId, JSONArray enabledNonCustomFields, JSONObject photoUploadConfig) throws Exception {
      DataObject layoutObject = DBUtil.getPersistence().get("SULayout", new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutId, 0));
      Row r = layoutObject.getFirstRow("SULayout");
      r.set("MODIFIED_TIME", System.currentTimeMillis());
      layoutObject.updateRow(r);
      DBUtil.getPersistence().update(layoutObject);
      DataObject obj = DBUtil.getPersistence().constructDataObject();
      DBUtil.getPersistence().delete(new Criteria(Column.getColumn("SUNonCustomFields", "LAYOUT_ID"), layoutId, 0));

      for (int i = 0; i < enabledNonCustomFields.length(); i++) {
         Row r1 = new Row("SUNonCustomFields");
         r1.set("LAYOUT_ID", r.get("LAYOUT_ID"));
         r1.set("ATTRIB_ACTION_ID", enabledNonCustomFields.getLong(i));
         r1.set("IS_ENABLED", 1L);
         obj.addRow(r1);
      }

      DBUtil.getPersistence().delete(new Criteria(Column.getColumn("SUPhotoUploadConfig", "LAYOUT_ID"), layoutId, 0));
      if (photoUploadConfig.length() > 0) {
         Row r2 = new Row("SUPhotoUploadConfig");
         r2.set("LAYOUT_ID", r.get("LAYOUT_ID"));
         r2.set("SIZE", photoUploadConfig.getLong("SIZE"));
         r2.set("WIDTH", photoUploadConfig.getLong("WIDTH"));
         r2.set("HEIGHT", photoUploadConfig.getLong("HEIGHT"));
         r2.set("EXTENSIONS", photoUploadConfig.optString("EXTENSIONS", null));
         obj.addRow(r2);
      }

      DBUtil.getPersistence().add(obj);
      JSONObject allURLProps = new JSONObject();
      JSONObject urlProps = new JSONObject();
      urlProps.put("CHILD_NODE_NAME", "file");
      urlProps.put("CHILD_NODE_VALUE", "UPLOADED_FILE");
      urlProps.put("CHILD_NODE_PROP_NAME", "allowed-extensions");
      urlProps.put("CHILD_NODE_PROP_VALUE", getAllowedFileExtensions());
      allURLProps.put("/ServletAPI/selfservice/updateProfilePhoto", urlProps);
      ADSMPersUtil.updateUrlDefinition(allURLProps);
   }

   public static String getAllowedFileExtensions() {
      try {
         Set<String> extensions = new HashSet<>();
         DataObject dO = DBUtil.getPersistence().get("SUPhotoUploadConfig", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("SUPhotoUploadConfig");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String layoutExtension = (String)row.get("EXTENSIONS");
               if (layoutExtension != null && !layoutExtension.isEmpty()) {
                  for (String extension : layoutExtension.split(",")) {
                     extensions.add(extension.trim());
                  }
               }
            }
         }

         return StringUtils.join(extensions, ",");
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in getAllowedFileExtensions ::" + var9.getMessage(), (Throwable)var9);
         return "";
      }
   }

   public static void updatePolicyVsLayout(JSONObject policyVsLayout) {
      try {
         Long[] policyIds = new Long[policyVsLayout.length()];
         Iterator policyIdsIterator = policyVsLayout.keys();
         int i = 0;

         while (policyIdsIterator.hasNext()) {
            policyIds[i++] = Long.parseLong(policyIdsIterator.next().toString());
         }

         Criteria crit = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyIds, 8);
         DataObject obj = DBUtil.getPersistence().get("PolicySULayout", crit);
         Iterator itr = obj.getRows("PolicySULayout");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            Long policyId = (Long)row.get("POLICY_ID");
            Long layoutId = policyVsLayout.getLong(policyId.toString());
            row.set("LAYOUT_ID", layoutId);
            obj.updateRow(row);
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the updatePolicyVsLayout ::" + var10.getMessage(), (Throwable)var10);
      }
   }

   public static boolean isAbleToDelete(Long layoutId) throws Exception {
      if (layoutId == 1L) {
         throw new ADSSPException("adssp_admin_selfupdate_layout_sorry_cant_del_default_lay");
      } else if (DBUtil.getColumnValue("PolicySULayout", "LAYOUT_ID", new Criteria(Column.getColumn("PolicySULayout", "LAYOUT_ID"), layoutId, 0)) != null) {
         throw new ADSSPException("adssp_admin_selfupdate_layout_unable_del_lay_assigned_policy");
      } else {
         return true;
      }
   }

   public static JSONArray getSUAttributeDetails() {
      JSONArray attributeGroups = new JSONArray();

      try {
         String actionsTable = "ADMPActionDetails";
         Long[] parentAttribs = new Long[]{8000L, 8800L};

         for (Long parentAttribId : parentAttribs) {
            Criteria parentCriteria = new Criteria(new Column(actionsTable, "PARENT_ID"), parentAttribId, 0);
            DataObject groupsDataObject = DBUtil.getPersistenceLite().get(actionsTable, parentCriteria);
            Iterator groupsIterator = groupsDataObject.getRows(actionsTable, parentCriteria);

            while (groupsIterator.hasNext()) {
               JSONObject group = new JSONObject();
               JSONArray groupAttributes = new JSONArray();
               Row groupRow = (Row)groupsIterator.next();
               Long groupActionId = (Long)groupRow.get("ACTION_ID");
               String groupName = (String)groupRow.get("ACTION_NAME");
               group.put("ACTION_ID", groupActionId);
               group.put("ACTION_NAME", groupName);
               Criteria groupAttributesCriteria = new Criteria(new Column(actionsTable, "PARENT_ID"), groupActionId, 0);
               DataObject groupAttributesDataObject = DBUtil.getPersistenceLite().get(actionsTable, groupAttributesCriteria);
               Iterator attributesIterator = groupAttributesDataObject.getRows(actionsTable);

               while (attributesIterator.hasNext()) {
                  JSONObject attribute = new JSONObject();
                  Row attributeRow = (Row)attributesIterator.next();
                  Long attribActionId = (Long)attributeRow.get("ACTION_ID");
                  String attribActionName = (String)attributeRow.get("ACTION_NAME");
                  attribute.put("ACTION_ID", attribActionId);
                  attribute.put("ACTION_NAME", attribActionName);
                  groupAttributes.put(attribute);
               }

               group.put("ATTRIBUTES", groupAttributes);
               attributeGroups.put(group);
            }
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, ":: Exception in the getSUAttributeDetails ::" + var22.getMessage(), (Throwable)var22);
      }

      return attributeGroups;
   }

   public static JSONObject getLayoutsByName(String layoutName, Long layoutId) {
      JSONObject layoutDetails = null;

      try {
         Criteria layoutCriteria = new Criteria(Column.getColumn("SULayout", "LAYOUT_NAME"), layoutName.trim(), 0, false);
         if (layoutId != null && layoutId > 0L) {
            layoutCriteria = layoutCriteria.and(new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutId, 1));
         }

         DataObject dataObject = DBUtil.getPersistence().get("SULayout", layoutCriteria);
         if (!dataObject.isEmpty()) {
            layoutDetails = new JSONObject();
            Row r = dataObject.getFirstRow("SULayout");
            layoutDetails.put("LAYOUT_ID", r.get("LAYOUT_ID"));
            layoutDetails.put("LAYOUT_NAME", r.get("LAYOUT_NAME"));
            layoutDetails.put("CREATED_TIME", r.get("CREATED_TIME"));
            layoutDetails.put("MODIFIED_TIME", r.get("MODIFIED_TIME"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the getLayoutsByName ::" + var6.getMessage(), (Throwable)var6);
      }

      return layoutDetails;
   }

   public static boolean isDefaultLayoutNameExist(String layoutName, Long layoutId, ADSSPResourceBundle rb) {
      try {
         Criteria layoutCriteria = new Criteria(Column.getColumn("SULayout", "LAYOUT_NAME"), "adssp.xml.sulayout.default_layout", 0, false);
         if (layoutId != null && layoutId > 0L) {
            layoutCriteria = layoutCriteria.and(new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutId, 1));
         }

         DataObject dataObject = DBUtil.getPersistence().get("SULayout", layoutCriteria);
         if (!dataObject.isEmpty()) {
            return layoutName.equalsIgnoreCase(rb.getString("adssp.xml.sulayout.default_layout"));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the isDefaultLayoutNameExist ::" + var5.getMessage(), (Throwable)var5);
      }

      return false;
   }

   public static void saveLayout(JSONObject layoutDetails, ADSSPResourceBundle rb) throws Exception {
      DataObject obj = DBUtil.getPersistence().constructDataObject();
      Long layoutID = layoutDetails.optLong("LAYOUT_ID");
      String layoutName = layoutDetails.optString("LAYOUT_NAME", null);
      JSONObject groupSeqVsName = layoutDetails.getJSONObject("GROUP_SEQ_VS_NAME");
      JSONObject groupSeqVsFields = layoutDetails.getJSONObject("GROUP_SEQ_VS_FIELDS");
      JSONArray rules = layoutDetails.getJSONArray("RULES");
      Row r = null;
      DataObject searchContainersObj = null;
      if (layoutID == 0L) {
         r = new Row("SULayout");
         r.set("LAYOUT_NAME", layoutName);
         r.set("CREATED_TIME", System.currentTimeMillis());
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         obj.addRow(r);
      } else {
         DataObject layoutDO = DBUtil.getPersistence().get("SULayout", new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutID, 0));
         r = layoutDO.getFirstRow("SULayout");
         r.set("LAYOUT_NAME", layoutName);
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         layoutDO.updateRow(r);
         DBUtil.getPersistence().update(layoutDO);
         Criteria deleteCriteria = new Criteria(Column.getColumn("SUSections", "LAYOUT_ID"), layoutID, 0);
         if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
            searchContainersObj = DBUtil.getPersistence()
               .get(new ArrayList<>(Arrays.asList("SUSections", "SUFields", "SUFieldVsDomainMapping", "SUFieldSearchContainers")), deleteCriteria);
         }

         DBUtil.getPersistence().delete(deleteCriteria);
      }

      Iterator groupSequenceIterator = groupSeqVsName.keys();

      while (groupSequenceIterator.hasNext()) {
         String groupSequence = (String)groupSequenceIterator.next();
         Row r1 = new Row("SUSections");
         r1.set("LAYOUT_ID", r.get("LAYOUT_ID"));
         r1.set("SECTION_NAME", groupSeqVsName.optString(groupSequence, null));
         r1.set("SECTION_SEQ", new Long(groupSequence));
         obj.addRow(r1);
         JSONArray fields = groupSeqVsFields.getJSONArray(groupSequence);

         for (int j = 0; j < fields.length(); j++) {
            JSONObject fieldObject = fields.getJSONObject(j);
            Long fieldActionId = fieldObject.getLong("ATTRIB_ACTION_ID");
            Row r2 = new Row("SUFields");
            r2.set("SECTION_ID", r1.get("SECTION_ID"));
            Iterator fieldKeys = fieldObject.keys();

            while (fieldKeys.hasNext()) {
               String keyName = (String)fieldKeys.next();
               if (!keyName.equals("SUDropDownVals") && !keyName.equals("SUCheckBoxVals") && !keyName.equals("SURadioButVals")) {
                  if (keyName.equals("MANAGER_CONTAINERS")) {
                     JSONObject fieldContainers = fieldObject.getJSONObject(keyName);
                     Iterator domains = fieldContainers.keys();

                     while (domains.hasNext()) {
                        String domainName = (String)domains.next();
                        if (searchContainersObj != null && !searchContainersObj.isEmpty()) {
                           Row suFDMOldRow = searchContainersObj.getRow(
                              "SUFieldVsDomainMapping", new Criteria(Column.getColumn("SUFieldVsDomainMapping", "DOMAIN_NAME"), domainName, 0, false)
                           );
                           searchContainersObj.deleteRows(
                              "SUFieldSearchContainers",
                              new Criteria(Column.getColumn("SUFieldSearchContainers", "CONFIG_ID"), suFDMOldRow.get("CONFIG_ID"), 0, false)
                           );
                           searchContainersObj.deleteRow(suFDMOldRow);
                        }

                        JSONObject containers = new JSONObject(fieldContainers.optString(domainName, null));
                        Row r3 = new Row("SUFieldVsDomainMapping");
                        r3.set("UNIQUE_ID", r2.get("UNIQUE_ID"));
                        r3.set("DOMAIN_NAME", domainName);
                        obj.addRow(r3);
                        Iterator objectTypeIds = containers.keys();

                        while (objectTypeIds.hasNext()) {
                           String objectTypeIdStr = (String)objectTypeIds.next();
                           if (objectTypeIdStr.equals("CONTAINER_DETAILS")) {
                              break;
                           }

                           Integer objectTypeId = new Integer(objectTypeIdStr);
                           JSONArray guids = (JSONArray)containers.get(objectTypeId.toString());

                           for (int l = 0; l < guids.length(); l++) {
                              Row r4 = new Row("SUFieldSearchContainers");
                              r4.set("CONFIG_ID", r3.get("CONFIG_ID"));
                              r4.set("OBJECT_TYPE_ID", objectTypeId);
                              if (OU_OBJECT_TYPE_ID.equals(objectTypeId)) {
                                 r4.set("OBJECT_VALUE", ((JSONObject)guids.get(l)).get("OBJECT_GUID").toString());
                              } else {
                                 r4.set("OBJECT_VALUE", guids.get(l).toString());
                              }

                              obj.addRow(r4);
                           }
                        }

                        if (searchContainersObj != null) {
                           Iterator<Row> oldSUFDMRows = searchContainersObj.getRows("SUFieldVsDomainMapping");

                           while (oldSUFDMRows.hasNext()) {
                              Row oldSUFDMRow = oldSUFDMRows.next();
                              oldSUFDMRow.set("UNIQUE_ID", r2.get("UNIQUE_ID"));
                              obj.addRow(oldSUFDMRow);
                           }

                           Iterator<Row> oldSUFSCRows = searchContainersObj.getRows("SUFieldSearchContainers");

                           while (oldSUFSCRows.hasNext()) {
                              Row oldSUFSCRow = oldSUFSCRows.next();
                              obj.addRow(oldSUFSCRow);
                           }
                        }
                     }
                  } else if (!keyName.equals("ATTRIB_TXT_KEY") && SUFIELDS_REQUIRED_COLUMNS.contains(keyName.toUpperCase())) {
                     String columnType = r2.getColumnType(keyName);
                     String columnValueStr = fieldObject.optString(keyName, null);
                     if (keyName.equals("ATTRIB_DISPLAY_TEXT")) {
                        String dispalyName = "";
                        Criteria c = new Criteria(Column.getColumn("ADMPactionDetails", "ACTION_ID"), fieldActionId, 0);
                        DataObject dObj = DBUtil.getPersistence().get("ADMPactionDetails", c);
                        if (dObj != null && !dObj.isEmpty()) {
                           Row row = dObj.getFirstRow("ADMPactionDetails");
                           dispalyName = (String)row.get("ACTION_NAME");
                        }

                        if (columnValueStr.equals(rb.getString(dispalyName))) {
                           columnValueStr = dispalyName;
                        }

                        String attribTxtKey = fieldObject.optString("ATTRIB_TXT_KEY", null);
                        if (columnValueStr.equals(rb.getString(attribTxtKey))) {
                           columnValueStr = attribTxtKey;
                        }
                     } else if (keyName.equals("PHONE_FORMAT")) {
                        columnValueStr = columnValueStr.toLowerCase();
                     }

                     Object columnValue = com.adventnet.sym.adsm.common.server.util.DBUtil.convert(columnValueStr, columnType);
                     r2.set(keyName, columnValue);
                  }
               } else {
                  JSONArray choices = fieldObject.getJSONArray(keyName);

                  for (int choiceIndex = 0; choiceIndex < choices.length(); choiceIndex++) {
                     JSONObject choice = choices.getJSONObject(choiceIndex);
                     Row dDRow = new Row(keyName);
                     dDRow.set("SECTION_ID", r1.get("SECTION_ID"));
                     dDRow.set("ATTRIB_ACTION_ID", fieldActionId);
                     dDRow.set("DISPLAY_VAL", choice.optString("DISPLAY_VAL", null));
                     dDRow.set("ORIGINAL_VAL", choice.optString("ORIGINAL_VAL", null));
                     dDRow.set("ISSELECTED", choice.optBoolean("ISSELECTED"));
                     obj.addRow(dDRow);
                  }
               }
            }

            obj.addRow(r2);
         }
      }

      DBUtil.getPersistence().add(obj);
      Long newLayoutId = (Long)r.get("LAYOUT_ID");
      if (layoutID == 0L) {
         addAdvanceLayoutDetails(newLayoutId);
      }

      if (layoutDetails.optBoolean("IS_COPY")) {
         addClonedAdvanceLayoutDetails(newLayoutId, layoutDetails.getLong("PARENT_LAYOUT_ID"));
      }

      ModificationRuleHandler.saveModificationRules(newLayoutId, rules);
   }

   public static void addClonedAdvanceLayoutDetails(Long newLayoutId, Long layoutID) throws Exception {
      JSONObject parentAdvancedLayoutDetails = getAdvanceLayoutDetails(layoutID);
      JSONObject enabledNonCustomFields = parentAdvancedLayoutDetails.getJSONObject("NON_CUSTOM_FIELDS");
      JSONArray NonCustomFieldsArray = new JSONArray();
      Iterator<String> keys = enabledNonCustomFields.keys();

      while (keys.hasNext()) {
         NonCustomFieldsArray.put(keys.next());
      }

      setAdvanceLayoutDetails(newLayoutId, NonCustomFieldsArray, parentAdvancedLayoutDetails.getJSONObject("PHOTO_UPLOAD_CONFIG"));
   }

   public static void addAdvanceLayoutDetails(Long layoutID) {
      try {
         DataObject obj = DBUtil.getPersistence().constructDataObject();
         Row r1 = new Row("SUNonCustomFields");
         r1.set("LAYOUT_ID", layoutID);
         r1.set("ATTRIB_ACTION_ID", 1956);
         r1.set("IS_ENABLED", 1L);
         obj.addRow(r1);
         r1 = new Row("SUNonCustomFields");
         r1.set("LAYOUT_ID", layoutID);
         r1.set("ATTRIB_ACTION_ID", 1960);
         r1.set("IS_ENABLED", 1L);
         obj.addRow(r1);
         r1 = new Row("SUNonCustomFields");
         r1.set("LAYOUT_ID", layoutID);
         r1.set("ATTRIB_ACTION_ID", 1961);
         r1.set("IS_ENABLED", 1L);
         obj.addRow(r1);
         Row r2 = new Row("SUPhotoUploadConfig");
         r2.set("LAYOUT_ID", layoutID);
         r2.set("SIZE", 100L);
         obj.addRow(r2);
         DBUtil.getPersistence().add(obj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in the addAdvanceLayoutDetails ::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public static String getUniqueLayoutName(String layoutNameKey, ADSSPResourceBundle rb) {
      String layoutName = rb.getString(layoutNameKey);
      List<String> layoutNames = new ArrayList<>();

      try {
         JSONObject layoutGeneralDetails = getLayoutsGeneralDetails();
         JSONArray allLayouts = layoutGeneralDetails.getJSONArray("ALL_LAYOUTS");

         for (int i = 0; i < allLayouts.length(); i++) {
            JSONObject layoutDetail = allLayouts.getJSONObject(i);
            layoutNames.add(layoutDetail.optString("LAYOUT_NAME", null));
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the getUniqueLayoutName ::" + var8.getMessage(), (Throwable)var8);
      }

      if (layoutNames.contains(layoutName) || !layoutName.equals(layoutNameKey)) {
         layoutName = layoutName + " - " + rb.getString("adssp.common.text.copy");
      }

      if (layoutNames.contains(layoutName)) {
         int i = 2;

         while (layoutNames.contains(layoutName + " (" + i + ")")) {
            i++;
         }

         layoutName = layoutName + " (" + i + ")";
      }

      return layoutName;
   }

   public static boolean isFieldPresent(Long actionId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SUFields", "ATTRIB_ACTION_ID"), actionId, 0);
         DataObject obj = DBUtil.getPersistence().get("SUFields", crit);
         return !obj.isEmpty();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the isFieldPresent ::" + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static void updateValidationFlag(Long actionId, String dataType) {
      int validationFlag = 0;

      try {
         Criteria crit = new Criteria(Column.getColumn("SUFields", "ATTRIB_ACTION_ID"), actionId, 0);
         DataObject obj = DBUtil.getPersistence().get("SUFields", crit);
         if (!obj.isEmpty()) {
            if (dataType.equalsIgnoreCase("INTEGER") || dataType.equalsIgnoreCase("BIGINT")) {
               validationFlag = 8;
            }

            Iterator itr = obj.getRows("SUFields");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               row.set("VALIDATION_FLAG", validationFlag);
               obj.updateRow(row);
            }

            DBUtil.getPersistence().update(obj);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in the updateValidationFlag ::" + var7.getMessage(), (Throwable)var7);
      }
   }

   public static void customizeLayout(HttpServletRequest request, Long policyId) {
      try {
         Long layoutId = new Long(request.getParameter("LAYOUT_ID"));
         LayoutHandler.updatePSULayout(policyId, layoutId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the customizeLayout ::" + var3.getMessage(), (Throwable)var3);
      }
   }
}
