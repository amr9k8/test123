package com.manageengine.idmf.fw.directory.zoho;

import com.adventnet.iam.GroupAPI;
import com.adventnet.iam.IAMProxy;
import com.adventnet.iam.OrgAPI;
import com.adventnet.iam.UserAPI;

public class ZohoDirectoryConstants {
   public static final UserAPI USER_API = IAMProxy.getInstance().getUserAPI();
   public static final OrgAPI ORG_API = IAMProxy.getInstance().getOrgAPI();
   public static final GroupAPI GROUP_API = IAMProxy.getInstance().getGroupAPI();
   public static final String FIRST_NAME = "FIRST_NAME";
   public static final String LAST_NAME = "LAST_NAME";
   public static final String EMAIL_ID = "EMAIL_ID";
   public static final String PASSWORD = "PASSWORD";
   public static final String DISPLAY_NAME = "DISPLAY_NAME";
   public static final String DESCRIPTION = "DESCRIPTION";
   public static final String EMPLOYEE_ID = "EMPLOYEE_ID";
   public static final String WORK_LOCATION = "OFFICE";
   public static final String TELEPHONE = "TELEPHONE_NUMBER";
   public static final String GENDER = "GENDER";
   public static final String DEPARTMENT = "DEPARTMENT";
   public static final String SEATING_LOCATION = "SEATING_LOCATION";
   public static final String LANGUAGE = "LANGUAGE";
   public static final String USER_ROLE = "USERROLE";
   public static final String TITLE = "TITLE";
   public static final String COMPANY_NAME = "COMPANY";
   public static final String MANAGER_ZUID = "MANAGER_ZUID";
   public static final String DATE_OF_BIRTH = "DATEOFBIRTH";
   public static final String DATE_OF_JOINING = "DATEOFJOINING";
   public static final String HOME_PHONE = "HOME_PHONE";
   public static final String MOBILE = "MOBILE";
   public static final String FAX = "FAX";
   public static final String STREET = "STREET";
   public static final String POBOX = "PO_BOX";
   public static final String CITY = "CITY";
   public static final String STATE = "STATE_PROVINCE";
   public static final String POSTAL_CODE = "ZIP_POSTAL";
   public static final String COUNTRY = "COUNTRY";
   public static final String NOTIFY_USER = "NOTIFYUSER";
   public static final String CUSTOM_ATTRIBUTES = "CUSTOMATTRIBUTES";
   public static final String IDMPOD = System.getProperty("service.name", "idmpod");
}
