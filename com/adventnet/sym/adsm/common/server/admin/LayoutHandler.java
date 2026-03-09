package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.usermanagement.AddUserHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LayoutHandler {
   public static final int TEXT_BOX = 1;
   public static final int TEXT_AREA = 2;
   public static final int DROP_DOWN = 3;
   public static final int CHECK_BOX = 4;
   public static final int RADIO_BUTTON = 5;
   public static final int BUILD_IN = 6;
   public static final int PHOTO_UPLOAD_ATTRIB = 1956;
   public static final int UPDATE_JPEG_ATTRIB = 1957;
   public static final int FORCE_UPDATE = 1958;
   public static final int EMAIL_VALIDATION = 2;
   public static final int MOBILE_NUM_VALIDATION = 4;
   public static final int NUMBER_VALIDATION = 8;
   public static final int LETTER_VALIDATION = 16;
   public static final String SU_LAYOUT_TABLE = "SULayout";
   private static Logger logger = Logger.getLogger("serverout");
   public static final Integer GROUP_OBJECT_TYPE_ID = 1;
   public static final Integer USER_OBJECT_TYPE_ID = 2;
   public static final Integer OU_OBJECT_TYPE_ID = 3;
   public static final Integer COMPUTER_OBJECT_TYPE_ID = 4;
   public static final Integer DOMAIN_OBJECT_TYPE_ID = 5;

   public static HashMap getLayouts() {
      LinkedHashMap<String, JSONObject> lNProps = new LinkedHashMap<>();

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("SULayout"));
         sq.addSelectColumn(Column.getColumn("SULayout", "LAYOUT_ID"));
         sq.addSelectColumn(Column.getColumn("SULayout", "LAYOUT_NAME"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SULayout", "LAYOUT_ID"), true));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         Iterator it = obj.getRows("SULayout");

         while (it.hasNext()) {
            JSONObject lNObj = new JSONObject();
            Row r = (Row)it.next();
            lNObj.put("LAYOUT_ID", (Long)r.get("LAYOUT_ID"));
            lNObj.put("LAYOUT_NAME", (String)r.get("LAYOUT_NAME"));
            lNProps.put(((Long)r.get("LAYOUT_ID")).toString(), lNObj);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return lNProps;
   }

   public static JSONObject getPolicyLayoutDetails() throws JSONException {
      JSONObject lNProps = new JSONObject();
      JSONObject policyVsLayout = new JSONObject();
      ArrayList appliedLayoutIds = new ArrayList();
      ArrayList layoutIds = new ArrayList();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SULayout"));
         sq.addSelectColumn(new Column(null, "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SULayout", "LAYOUT_ID"), true));
         sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("PolicySULayout"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("PolicySULayout"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         DataObject obj = CommonUtil.getPersistenceLite().get(sq);
         Iterator it = obj.getRows("SULayout");

         while (it.hasNext()) {
            JSONObject lNObj = new JSONObject();
            Row r = (Row)it.next();
            Long layoutId = (Long)r.get("LAYOUT_ID");
            layoutIds.add(layoutId);
            lNObj.put("LAYOUT_ID", layoutId);
            lNObj.put("LAYOUT_NAME", (String)r.get("LAYOUT_NAME"));
            lNObj.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
            lNObj.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
            Criteria crit = new Criteria(Column.getColumn("PolicySULayout", "LAYOUT_ID"), layoutId, 0);
            StringBuilder policiesTxt = new StringBuilder();
            Iterator itr = obj.getRows("PolicySULayout", crit);

            while (itr.hasNext()) {
               if (!appliedLayoutIds.contains(layoutId)) {
                  appliedLayoutIds.add(layoutId);
               }

               Row row = (Row)itr.next();
               Long policyId = (Long)row.get("POLICY_ID");
               Criteria policyCrit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
               Row policyRow = obj.getRow("PolicyConfiguration", policyCrit);
               String policyName = (String)policyRow.get("POLICY_NAME");
               policiesTxt.append(policyName).append(",");
               policyVsLayout.put(policyId.toString(), layoutId.toString());
            }

            if (policiesTxt.length() > 0) {
               policiesTxt.setLength(policiesTxt.length() - 1);
            } else {
               policiesTxt.append("-");
            }

            lNObj.put("APPLIED_POLICIES_TEXT", policiesTxt);
            lNProps.put(layoutId.toString(), lNObj.toString());
            lNProps.put("POLICY_VS_LAYOUT", policyVsLayout);
            lNProps.put("APPLIED_LAYOUTS", appliedLayoutIds);
            lNProps.put("LAYOUT_IDS", layoutIds);
            lNProps.put("STATUS", "SUCCESS");
         }
      } catch (Exception var18) {
         var18.printStackTrace();
         if (var18.getMessage() != null) {
            lNProps.put("STATUS", var18.getMessage());
         }
      }

      return lNProps;
   }

   public static JSONObject getLayoutByName(String layoutName) {
      JSONObject layoutDetails = null;

      try {
         DataObject layoutObjs = CommonUtil.getPersistence().get("SULayout", new Criteria(Column.getColumn("SULayout", "LAYOUT_NAME"), layoutName, 0, false));
         if (!layoutObjs.isEmpty()) {
            layoutDetails = new JSONObject();
            Row r = layoutObjs.getFirstRow("SULayout");
            layoutDetails.put("LAYOUT_ID", (Long)r.get("LAYOUT_ID"));
            layoutDetails.put("LAYOUT_NAME", (String)r.get("LAYOUT_NAME"));
            layoutDetails.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
            layoutDetails.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return layoutDetails;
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
         DataObject obj = CommonUtil.getPersistenceLite().get(sq);
         if (!obj.isEmpty()) {
            isManagerSearchAllowed = true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isManagerSearchAllowed;
   }

   public static Hashtable getLayoutDetails(HashMap layoutProps) {
      Hashtable hash = new Hashtable();

      try {
         Long loginId = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getLoginId() : (Long)layoutProps.get("LOGIN_ID");
         Long layoutID = (Long)layoutProps.get("LAYOUT_ID");
         Boolean adminView = (Boolean)layoutProps.get("ADMIN_VIEW");
         AdventNetResourceBundle rb = (AdventNetResourceBundle)layoutProps.get("RESOURCE_BUNDLE");
         ArrayList actionList = new ArrayList();
         ArrayList mandatoryAttribs = new ArrayList();
         DataObject aNameObj = CommonUtil.getPersistence().get("ADSMAttributeDetails", (Criteria)null);
         String layoutName = "";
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
            String grpTable = CommonUtil.getDomainGroupTableName(domainName);
            sq.addJoin(
               new Join(Table.getTable("SUFieldSearchContainers"), Table.getTable(grpTable), new String[]{"OBJECT_VALUE"}, new String[]{"OBJECT_GUID"}, 1)
            );
         }

         sq.setCriteria(lC);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SUSections", "SECTION_SEQ"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("SUFields", "ATTRIB_SEQ"), true));
         DataObject lObj = CommonUtil.getPersistence().get(sq);
         if (!lObj.isEmpty()) {
            Row r = lObj.getFirstRow("SULayout");
            layoutName = rb.getString((String)r.get("LAYOUT_NAME"));
            String sIdArr = "new Array(";
            JSONObject groups = new JSONObject();
            JSONObject fields = new JSONObject();
            int index = 0;
            Iterator sIt = lObj.getRows("SUSections");

            while (sIt.hasNext()) {
               JSONObject sN = new JSONObject();
               Row sR = (Row)sIt.next();
               sN.put("SECTION_NAME", rb.getString((String)sR.get("SECTION_NAME")));
               sN.put("SECTION_NAME_KEY", (String)sR.get("SECTION_NAME"));
               sN.put("SECTION_SEQ", (Long)sR.get("SECTION_SEQ"));
               if (index != 0) {
                  sIdArr = sIdArr + ",";
               }

               sIdArr = sIdArr + "\"" + ((Long)sR.get("SECTION_SEQ")).toString() + "\"";
               index++;
               groups.put(((Long)sR.get("SECTION_SEQ")).toString(), sN.toString());
               Criteria fC = new Criteria(Column.getColumn("SUFields", "SECTION_ID"), sR.get("SECTION_ID"), 0);
               StringBuilder fAs = new StringBuilder();
               fAs.append("[");
               int ch = 0;

               for (Iterator fIt = lObj.getRows("SUFields", fC); fIt.hasNext(); ch++) {
                  Row fR = (Row)fIt.next();
                  List cL = fR.getColumns();
                  actionList.add((Long)fR.get("ATTRIB_ACTION_ID"));
                  if ((Boolean)fR.get("ISMANDATORY")) {
                     mandatoryAttribs.add((Long)fR.get("ATTRIB_ACTION_ID"));
                  }

                  if (ch != 0) {
                     fAs.append(",");
                  }

                  JSONObject fA = new JSONObject();

                  for (int i = 0; i < cL.size(); i++) {
                     if (((String)cL.get(i)).equals("ATTRIB_DISPLAY_TEXT")) {
                        fA.put((String)cL.get(i), rb.getString((String)fR.get((String)cL.get(i))));
                        fA.put("ATTRIB_TXT_KEY", (String)fR.get((String)cL.get(i)));
                     } else {
                        fA.put((String)cL.get(i), fR.get((String)cL.get(i)));
                     }

                     if ((Long)fR.get("ATTRIB_ACTION_ID") == 1213L && "DEFAULT_VALUE".equals((String)cL.get(i))) {
                        String managerDN = (String)fR.get("DEFAULT_VALUE");
                        String managerText = "";

                        try {
                           if (managerDN != null && managerDN.indexOf("DC=") != -1) {
                              String getDNCfromManagerDN = managerDN.substring(managerDN.indexOf("DC="), managerDN.length());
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
                           var55.printStackTrace();
                        }

                        fA.put("DEFAULT_MANAGER_TEXT", managerText);
                        JSONObject managerContainers = new JSONObject();
                        Criteria domainCrit = null;
                        if (loginId != null && !ADMPRoleHandler.isADSSPUser(loginId)) {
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
                           String grpTable = CommonUtil.getDomainGroupTableName(domName);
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
                                 cont.put("OBJECT_NAME", (String)ouRow.get("NAME"));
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
                                 cont.put("OBJECT_NAME", (String)ouRow.get("DISPLAY_NAME"));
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

                           containers.put(OU_OBJECT_TYPE_ID.toString(), ouGuids);
                           containers.put(GROUP_OBJECT_TYPE_ID.toString(), grpGuids);
                           containers.put("CONTAINER_DETAILS", contDetails);
                           managerContainers.put(domName, containers);
                        }

                        fA.put("MANAGER_CONTAINERS", managerContainers);
                     }

                     if (((String)cL.get(i)).equals("ATTRIB_ACTION_ID")) {
                        Criteria aNC = new Criteria(Column.getColumn("ADSMAttributeDetails", "MODIFY_ID"), fR.get((String)cL.get(i)), 0);
                        Row aNR = aNameObj.getRow("ADSMAttributeDetails", aNC);
                        fA.put("ATTRIB_ACTION_NAME", rb.getString((String)aNR.get("ATTRIB_COLUMN_NAME")));
                        fA.put("ATTRIB_DATA_HANDLER_TYPE", aNR.get("DATA_HANDLER_TYPE"));
                     }
                  }

                  Long fId = (Long)fR.get("FIELD_ID");
                  if (fId == 3L || fId == 4L || fId == 5L) {
                     String mulVal = "[";
                     String tN = "SUDropDownVals";
                     if (fId == 4L) {
                        tN = "SUCheckBoxVals";
                     } else if (fId == 5L) {
                        tN = "SURadioButVals";
                     }

                     Criteria mVC = new Criteria(Column.getColumn(tN, "ATTRIB_ACTION_ID"), fR.get("ATTRIB_ACTION_ID"), 0);
                     mVC = mVC.and(Column.getColumn(tN, "SECTION_ID"), sR.get("SECTION_ID"), 0);
                     lObj.sortRows(tN, new SortColumn[]{new SortColumn(Column.getColumn(tN, "UNIQUE_ID"), true)});
                     int ch1 = 0;

                     for (Iterator mVIt = lObj.getRows(tN, mVC); mVIt.hasNext(); ch1++) {
                        if (ch1 != 0) {
                           mulVal = mulVal + ",";
                        }

                        Row mVR = (Row)mVIt.next();
                        String orgVal = (String)mVR.get("ORIGINAL_VAL");
                        String disVal = (String)mVR.get("DISPLAY_VAL");
                        Boolean selected = (Boolean)mVR.get("ISSELECTED");
                        JSONObject vals = new JSONObject();
                        vals.put("ORIGINAL_VAL", orgVal);
                        vals.put("DISPLAY_VAL", disVal);
                        vals.put("ISSELECTED", selected);
                        mulVal = mulVal + vals.toString();
                     }

                     mulVal = mulVal + "]";
                     fA.put(tN, mulVal);
                  }

                  fAs.append(fA.toString());
               }

               fAs.append("]");
               fields.put(((Long)sR.get("SECTION_SEQ")).toString(), new String(fAs));
            }

            sIdArr = sIdArr + ")";
            JSONObject nonCustomFields = new JSONObject();
            if (lObj.containsTable("SUNonCustomFields")) {
               Iterator fIt = lObj.getRows("SUNonCustomFields");

               while (fIt.hasNext()) {
                  Row fRx = (Row)fIt.next();
                  nonCustomFields.put(((Long)fRx.get("ATTRIB_ACTION_ID")).toString(), (String)fRx.get("IS_ENABLED"));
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

            hash.put("layoutName", layoutName);
            hash.put("seqIds", sIdArr);
            hash.put("groups", groups.toString());
            hash.put("fields", fields.toString());
            hash.put("actionList", actionList);
            hash.put("mandatoryAttribs", mandatoryAttribs);
            hash.put("nonCustomFields", nonCustomFields.toString());
            hash.put("photoUploadConfig", photoUploadConfig.toString());
            hash.put("rules", ModificationRuleHandler.getLayoutRules(layoutID, adminView, rb));
         }
      } catch (Exception var56) {
         var56.printStackTrace();
      }

      return hash;
   }

   public static ArrayList saveLayout(Hashtable layoutDet) {
      ArrayList list = new ArrayList();

      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         String lIdStr = (String)layoutDet.get("layoutID");
         Long layoutID = 0L;
         if (!lIdStr.equals("")) {
            layoutID = new Long(lIdStr);
         }

         String operation = (String)layoutDet.get("operation");
         AdventNetResourceBundle rb = (AdventNetResourceBundle)layoutDet.get("RESOURCE_BUNDLE");
         String layoutName = (String)layoutDet.get("layoutName");
         String groupsName = ((String)layoutDet.get("groupsName")).replace("\\", "\\\\");
         String fieldProps = ((String)layoutDet.get("fieldProps")).replace("\\", "\\\\").replace("\n", "\\n");
         String rules = (String)layoutDet.get("rules");
         JSONObject gNObj = new JSONObject(groupsName);
         JSONObject fPObj = new JSONObject(fieldProps);
         JSONObject rulesObj = new JSONObject(rules);
         Row r = null;
         JSONObject layoutDetails = getLayoutByName(layoutName);
         if (layoutDetails != null && (operation.equals("add") || layoutID != layoutDetails.getLong("LAYOUT_ID"))) {
            layoutDetails.put("OPERATION", operation);
            layoutDetails.put("STATUS", "FAILURE");
            list.add(layoutDetails);
            return list;
         }

         DataObject searchContainersObj = null;
         if (operation.equals("add")) {
            r = new Row("SULayout");
            r.set("LAYOUT_NAME", layoutName);
            r.set("CREATED_TIME", System.currentTimeMillis());
            r.set("MODIFIED_TIME", System.currentTimeMillis());
            obj.addRow(r);
         } else {
            Criteria lC = new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutID, 0);
            DataObject lObj = CommonUtil.getPersistence().get("SULayout", lC);
            r = lObj.getFirstRow("SULayout");
            r.set("LAYOUT_NAME", layoutName);
            r.set("MODIFIED_TIME", System.currentTimeMillis());
            lObj.updateRow(r);
            CommonUtil.getPersistence().update(lObj);
            Criteria delC = new Criteria(Column.getColumn("SUSections", "LAYOUT_ID"), layoutID, 0);
            if (!ADMPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
               searchContainersObj = CommonUtil.getPersistence()
                  .get(new ArrayList<>(Arrays.asList("SUSections", "SUFields", "SUFieldVsDomainMapping", "SUFieldSearchContainers")), delC);
            }

            CommonUtil.getPersistence().delete(delC);
         }

         JSONArray gNSeqs = gNObj.names();

         for (int i = 0; i < gNSeqs.length(); i++) {
            String gNSeq = gNSeqs.getString(i);
            Row r1 = new Row("SUSections");
            r1.set("LAYOUT_ID", r.get("LAYOUT_ID"));
            r1.set("SECTION_NAME", StrUtil.htmlUnescape(gNObj.optString(gNSeq, null)));
            r1.set("SECTION_SEQ", new Long(gNSeq));
            obj.addRow(r1);
            JSONArray fPArr = new JSONArray(fPObj.optString(gNSeq, null));

            for (int j = 0; j < fPArr.length(); j++) {
               JSONObject fAObj = new JSONObject(fPArr.getString(j));
               JSONArray keysName = fAObj.names();
               Row r2 = new Row("SUFields");
               r2.set("SECTION_ID", r1.get("SECTION_ID"));

               for (int k = 0; k < keysName.length(); k++) {
                  String keyName = keysName.getString(k);
                  if (!keyName.equals("SUDropDownVals") && !keyName.equals("SUCheckBoxVals") && !keyName.equals("SURadioButVals")) {
                     if (!keyName.equals("MANAGER_FIELD_CONTAINERS")) {
                        if (!keyName.equals("ATTRIB_TXT_KEY")) {
                           String columnType = r2.getColumnType(keyName);
                           String columnValueStr = StrUtil.htmlUnescape(fAObj.optString(keyName, null));
                           if (keyName.equals("ATTRIB_DISPLAY_TEXT")) {
                              String dispalyName = "";
                              Criteria c = new Criteria(Column.getColumn("ADMPactionDetails", "ACTION_ID"), fAObj.getLong("ATTRIB_ACTION_ID"), 0);
                              DataObject dObj = CommonUtil.getPersistence().get("ADMPactionDetails", c);
                              if (dObj != null && !dObj.isEmpty()) {
                                 Row row = dObj.getFirstRow("ADMPactionDetails");
                                 dispalyName = (String)row.get("ACTION_NAME");
                              }

                              if (columnValueStr.equals(rb.getString(dispalyName))) {
                                 columnValueStr = dispalyName;
                              }

                              String attribTxtKey = StrUtil.htmlUnescape(fAObj.optString("ATTRIB_TXT_KEY", null));
                              if (columnValueStr.equals(rb.getString(attribTxtKey))) {
                                 columnValueStr = attribTxtKey;
                              }
                           }

                           Object columnValue = DBUtil.convert(columnValueStr, columnType);
                           r2.set(keyName, columnValue);
                        }
                     } else {
                        JSONObject fieldContainers = new JSONObject(fAObj.optString(keyName, null));
                        Iterator<String> domains = fieldContainers.keys();

                        while (domains.hasNext()) {
                           String domainName = domains.next();
                           if (searchContainersObj != null && !searchContainersObj.isEmpty()) {
                              Row suFDMOldRow = searchContainersObj.getRow(
                                 "SUFieldVsDomainMapping", new Criteria(Column.getColumn("SUFieldVsDomainMapping", "DOMAIN_NAME"), domainName, 0, false)
                              );
                              searchContainersObj.deleteRows(
                                 "SUFieldSearchContainers",
                                 new Criteria(Column.getColumn("SUFieldSearchContainers", "CONFIG_ID"), (Long)suFDMOldRow.get("CONFIG_ID"), 0, false)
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
                              Integer objectTypeId = new Integer(objectTypeIdStr);
                              JSONArray guids = (JSONArray)containers.get(objectTypeId.toString());

                              for (int l = 0; l < guids.length(); l++) {
                                 Row r4 = new Row("SUFieldSearchContainers");
                                 r4.set("CONFIG_ID", r3.get("CONFIG_ID"));
                                 r4.set("OBJECT_TYPE_ID", objectTypeId);
                                 r4.set("OBJECT_VALUE", guids.get(l).toString());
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
                     }
                  } else {
                     JSONObject dDArr = new JSONObject(fAObj.optString(keyName, null));
                     JSONArray dDFSeq = dDArr.names();

                     for (int v = 0; v < dDFSeq.length(); v++) {
                        JSONObject dDFDets = new JSONObject(dDArr.optString(Integer.toString(v + 1), null));
                        String orgVal = StrUtil.htmlUnescape(dDFDets.optString("ORIGINAL_VAL", null));
                        String disVal = StrUtil.htmlUnescape(dDFDets.optString("DISPLAY_VAL", null));
                        String isSel = dDFDets.optString("ISSELECTED", null);
                        Row dDRow = new Row(keyName);
                        dDRow.set("SECTION_ID", r1.get("SECTION_ID"));
                        dDRow.set("ATTRIB_ACTION_ID", Long.parseLong(fAObj.optString("ATTRIB_ACTION_ID", null)));
                        dDRow.set("DISPLAY_VAL", disVal);
                        dDRow.set("ORIGINAL_VAL", orgVal);
                        dDRow.set("ISSELECTED", Boolean.parseBoolean(isSel));
                        obj.addRow(dDRow);
                     }
                  }
               }

               obj.addRow(r2);
            }
         }

         CommonUtil.getPersistence().add(obj);
         Long lID = (Long)r.get("LAYOUT_ID");
         if (operation.equals("add")) {
            addAdvanceLayoutDetails(lID);
         }

         JSONObject toShow = new JSONObject();
         String lName = (String)r.get("LAYOUT_NAME");
         toShow.put("LAYOUT_ID", lID);
         toShow.put("LAYOUT_NAME", layoutName);
         toShow.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
         toShow.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
         toShow.put("OPERATION", operation);
         toShow.put("STATUS", "SUCCESS");
         list.add(toShow);
         ModificationRuleHandler.saveModificationRules(lID, rulesObj);
      } catch (Exception var39) {
         var39.printStackTrace();
      }

      return list;
   }

   public static void deleteLayout(Long layoutID) {
      try {
         Criteria c = new Criteria(Column.getColumn("PolicySULayout", "LAYOUT_ID"), layoutID, 0);
         DataObject obj = CommonUtil.getPersistence().get("PolicySULayout", c);
         if (obj.isEmpty()) {
            ModificationRuleHandler.deleteModificationRules(layoutID);
            Criteria delC = new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutID, 0);
            CommonUtil.getPersistence().delete(delC);
         } else {
            logger.log(Level.INFO, "Unable to delete. This layout is assigned to a policy/policies. Layout ID:" + layoutID);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static Long getLayoutID(Long policyId) {
      Long layoutId = 0L;

      try {
         Criteria lC = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyId, 0);
         DataObject lObj = CommonUtil.getPersistence().get("PolicySULayout", lC);
         if (lObj != null && !lObj.isEmpty()) {
            Row r = lObj.getFirstRow("PolicySULayout");
            layoutId = (Long)r.get("LAYOUT_ID");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return layoutId;
   }

   public static void updatePSULayout(Long policyId, Long layoutId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("PolicySULayout", crit);
         if (obj.isEmpty()) {
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("PolicySULayout");
            r.set("POLICY_ID", policyId);
            r.set("LAYOUT_ID", layoutId);
            dataObject.addRow(r);
            CommonUtil.getPersistence().add(dataObject);
         } else {
            Row r = obj.getFirstRow("PolicySULayout");
            r.set("LAYOUT_ID", layoutId);
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void deletePSULayout(Long policyId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("PolicySULayout", crit);
         if (!obj.isEmpty()) {
            CommonUtil.getPersistence().delete(crit);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Hashtable getAdvanceLayoutDetails(Long layoutID) {
      Hashtable hash = new Hashtable();

      try {
         JSONObject nonCustomFields = new JSONObject();
         Criteria nCFC = new Criteria(Column.getColumn("SUNonCustomFields", "LAYOUT_ID"), layoutID, 0);
         DataObject nCFObj = CommonUtil.getPersistence().get("SUNonCustomFields", nCFC);
         if (!nCFObj.isEmpty()) {
            Iterator fIt = nCFObj.getRows("SUNonCustomFields");

            while (fIt.hasNext()) {
               Row fR = (Row)fIt.next();
               nonCustomFields.put(((Long)fR.get("ATTRIB_ACTION_ID")).toString(), (String)fR.get("IS_ENABLED"));
            }
         } else {
            nonCustomFields.put("EMPTY_ELEMENT", "TO_AVOID_NULLABLE_JSON");
         }

         JSONObject photoUploadConfig = new JSONObject();
         Criteria pUCC = new Criteria(Column.getColumn("SUPhotoUploadConfig", "LAYOUT_ID"), layoutID, 0);
         DataObject pUCObj = CommonUtil.getPersistence().get("SUPhotoUploadConfig", pUCC);
         if (!pUCObj.isEmpty()) {
            Iterator fIt = pUCObj.getRows("SUPhotoUploadConfig");

            while (fIt.hasNext()) {
               Row fR = (Row)fIt.next();
               photoUploadConfig.put("SIZE", fR.get("SIZE"));
               photoUploadConfig.put("WIDTH", fR.get("WIDTH"));
               photoUploadConfig.put("HEIGHT", fR.get("HEIGHT"));
               photoUploadConfig.put("EXTENSIONS", fR.get("EXTENSIONS"));
            }
         } else {
            photoUploadConfig.put("EMPTY_ELEMENT", "TO_AVOID_NULLABLE_JSON");
         }

         hash.put("nonCustomFields", nonCustomFields.toString());
         hash.put("photoUploadConfig", photoUploadConfig.toString());
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return hash;
   }

   public static String getAllowedFileExtensions() {
      String fileExtensions = "";

      try {
         DataObject dO = CommonUtil.getPersistence().get("SUPhotoUploadConfig", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("SUPhotoUploadConfig");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               fileExtensions = fileExtensions + row.get("EXTENSIONS") + ",";
            }
         }

         String[] fileExtnList = fileExtensions.split(",");
         List<String> listString = new ArrayList<>();

         for (int i = 0; i < fileExtnList.length; i++) {
            listString.add(fileExtnList[i]);
         }

         Set<String> setString = new HashSet<>(listString);
         listString.clear();
         listString.addAll(setString);
         fileExtnList = listString.toArray(new String[listString.size()]);
         fileExtensions = fileExtnList[0];

         for (int i = 1; i < fileExtnList.length; i++) {
            fileExtensions = fileExtensions + "," + fileExtnList[i];
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return fileExtensions;
   }

   public static void addAdvanceLayoutDetails(Long layoutID) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Row r1 = new Row("SUNonCustomFields");
         r1.set("LAYOUT_ID", layoutID);
         r1.set("ATTRIB_ACTION_ID", 1956);
         r1.set("IS_ENABLED", 1L);
         obj.addRow(r1);
         Row r2 = new Row("SUPhotoUploadConfig");
         r2.set("LAYOUT_ID", layoutID);
         r2.set("SIZE", 100L);
         obj.addRow(r2);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void updatePolicyLayouts(JSONObject policyVsLayout) {
      try {
         ArrayList<Long> policyIds = new ArrayList<>();
         Iterator policyIdsItr = policyVsLayout.keys();

         while (policyIdsItr.hasNext()) {
            policyIds.add(Long.parseLong((String)policyIdsItr.next()));
         }

         Criteria crit = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyIds.toArray(), 8);
         DataObject obj = CommonUtil.getPersistence().get("PolicySULayout", crit);
         Iterator itr = obj.getRows("PolicySULayout");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            Long policyId = (Long)row.get("POLICY_ID");
            Long layoutId = Long.parseLong(policyVsLayout.get(policyId.toString()).toString());
            row.set("LAYOUT_ID", layoutId);
            obj.updateRow(row);
         }

         CommonUtil.getPersistenceLite().update(obj);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static boolean isFieldPresent(Long actionId) {
      boolean isPresent = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("SUFields", "ATTRIB_ACTION_ID"), actionId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SUFields", crit);
         if (!obj.isEmpty()) {
            isPresent = true;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isPresent;
   }

   public static void updateValidationFlag(Long actionId, String dataType) {
      int validationFlag = 0;

      try {
         Criteria crit = new Criteria(Column.getColumn("SUFields", "ATTRIB_ACTION_ID"), actionId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SUFields", crit);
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

            CommonUtil.getPersistenceLite().update(obj);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static String getAttributeDisplayText(Long actionId, Long layoutId, boolean escapeHtml) {
      String displayText = "";

      try {
         Criteria c = new Criteria(Column.getColumn("SUSections", "LAYOUT_ID"), layoutId, 0);
         DataObject dobj = CommonUtil.getPersistence().get("SUSections", c);
         ArrayList sectionsList = new ArrayList();
         if (!dobj.isEmpty()) {
            Iterator it = dobj.getRows("SUSections");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               sectionsList.add((Long)row.get("SECTION_ID"));
            }
         }

         c = new Criteria(Column.getColumn("SUFields", "ATTRIB_ACTION_ID"), actionId, 0);
         dobj = CommonUtil.getPersistence().get("SUFields", c);
         if (!dobj.isEmpty()) {
            Iterator it = dobj.getRows("SUFields");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               if (sectionsList.contains((Long)row.get("SECTION_ID"))) {
                  displayText = (String)row.get("ATTRIB_DISPLAY_TEXT");
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in getAttributeDisplayText::" + var9.getMessage());
      }

      if (escapeHtml) {
         displayText = StringUtil.htmlEscape(displayText);
      }

      return displayText;
   }

   public static Hashtable getUserMFDetails(String userName, String domainName, Long policyId) {
      Hashtable MFprop = new Hashtable();
      Boolean isAllMFPopulated = true;
      Boolean isMFUpdateForced = false;

      try {
         Long layoutId = getLayoutID(policyId);
         ArrayList mandatoryAttribs = getMandatoryAttribs(layoutId);
         String userDN = "";
         String tableName = CommonUtil.getDomainUserTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), userName, 0);
         DataObject dobj = CommonUtil.getPersistence().get(tableName, crit);
         if (dobj != null && !dobj.isEmpty()) {
            Row row = dobj.getFirstRow(tableName);
            userDN = (String)row.get("DN_STRING");
         }

         Properties userDetails = ADHandler.getObjectProperties(domainName, 1L, userDN, mandatoryAttribs);

         for (Object value : mandatoryAttribs) {
            ArrayList vlist = (ArrayList)userDetails.get((String)value);
            if (vlist == null) {
               isAllMFPopulated = false;
               break;
            }
         }

         Hashtable LayoutDet = getAdvanceLayoutDetails(layoutId);
         String str = (String)LayoutDet.get("nonCustomFields");
         JSONObject nonCustomFields = new JSONObject(str);
         if (nonCustomFields.has(Integer.toString(1958))) {
            String isEnabled = nonCustomFields.optString(Integer.toString(1958), null);
            if (isEnabled.equals("1")) {
               isMFUpdateForced = true;
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      MFprop.put("isAllMFPopulated", isAllMFPopulated);
      MFprop.put("isMFUpdateForced", isMFUpdateForced);
      return MFprop;
   }

   public static ArrayList getMandatoryAttribs(Long layoutId) {
      ArrayList mandatoryAttribs = new ArrayList();
      ArrayList list = new ArrayList();

      try {
         Criteria lC = new Criteria(Column.getColumn("SULayout", "LAYOUT_ID"), layoutId, 0);
         SelectQueryImpl sq = new SelectQueryImpl(new Table("SULayout"));
         sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("SUSections"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SULayout"), Table.getTable("SUNonCustomFields"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         sq.addJoin(new Join(Table.getTable("SUSections"), Table.getTable("SUFields"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 1));
         sq.setCriteria(lC);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SUSections", "SECTION_SEQ"), true));
         sq.addSortColumn(new SortColumn(Column.getColumn("SUFields", "ATTRIB_SEQ"), true));
         DataObject lObj = CommonUtil.getPersistence().get(sq);
         if (!lObj.isEmpty()) {
            Iterator sIt = lObj.getRows("SUSections");

            while (sIt.hasNext()) {
               Row sR = (Row)sIt.next();
               Criteria fC = new Criteria(Column.getColumn("SUFields", "SECTION_ID"), sR.get("SECTION_ID"), 0);
               Iterator fIt = lObj.getRows("SUFields", fC);

               while (fIt.hasNext()) {
                  Row fR = (Row)fIt.next();
                  if ((Boolean)fR.get("ISMANDATORY")) {
                     mandatoryAttribs.add((Long)fR.get("ATTRIB_ACTION_ID"));
                  }
               }
            }
         }

         for (Hashtable hash : AddUserHandler.getInstance().getAttributeDetailsForActionIds(mandatoryAttribs)) {
            String ldapName = (String)hash.get("ATTRIB_LDAP_NAME");
            list.add(ldapName);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return list;
   }
}
