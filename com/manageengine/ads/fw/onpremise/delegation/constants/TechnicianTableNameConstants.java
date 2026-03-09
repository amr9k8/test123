package com.manageengine.ads.fw.onpremise.delegation.constants;

public class TechnicianTableNameConstants {
   public static final class ADSADUSERGENERALDETAILS {
      public static final String TABLE = "ADSADUserGeneralDetails";
      public static final String DOMAIN_ID = "DOMAIN_ID";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String SAM_ACCOUNT_NAME = "SAM_ACCOUNT_NAME";
      public static final String CANONICAL_NAME = "CANONICAL_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String IS_DELETED = "IS_DELETED";
   }

   public static final class ADSCOMPONENTROLESVSPRODUCTS {
      public static final String TABLE = "ADSComponentRolesVsProducts";
      public static final String COMPONENT_ROLE_ID = "COMPONENT_ROLE_ID";
      public static final String PRODUCT_ID = "PRODUCT_ID";
   }

   public static final class ADSDELEGATIONSYNCMODULES {
      public static final String TABLE = "ADSDelegationSyncModules";
      public static final String MODULE_NAME = "MODULE_NAME";
      public static final String SYNC_COLUMN_NAME = "SYNC_COLUMN_NAME";
      public static final String DELEGTYPE_VS_PRODUCT_ID = "DELEGTYPE_VS_PRODUCT_ID";
   }

   public static final class ADSDELEGATIONTYPES {
      public static final String TABLE = "ADSDelegationTypes";
      public static final String DELEGATION_TYPE = "DELEGATION_TYPE";
      public static final String DELEGATION_TYPE_ID = "DELEGATION_TYPE_ID";
   }

   public static final class ADSDELEGATIONTYPEVSPRODUCTS {
      public static final String TABLE = "ADSDelegationTypeVsProducts";
      public static final String DELEGTYPE_VS_PRODUCT_ID = "DELEGTYPE_VS_PRODUCT_ID";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String DELEGATION_TYPE_ID = "DELEGATION_TYPE_ID";
   }

   public static final class ADSPRODUCTDELEGATIONDETAILS {
      public static final String TABLE = "ADSProductDelegationDetails";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String IS_AD_AUTHENTICATION_AVAILABLE = "IS_AD_AUTHENTICATION_AVAILABLE";
      public static final String IS_PRODUCT_AUTHENTICATION_AVAILABLE = "IS_PRODUCT_AUTHENTICATION_AVAILABLE";
      public static final String IS_MULTI_ROLE_SELECTION = "IS_MULTI_ROLE_SELECTION";
      public static final String ADMIN_ROLE_FOR_ALL_DELEGATION = "ADMIN_ROLE_FOR_ALL_DELEGATION";
      public static final String SELECT_ALL_DELEGATION_AVAILABLE = "SELECT_ALL_DELEGATION_AVAILABLE";
      public static final String DELEGATION_TYPE = "DELEGATION_TYPE";
   }

   public static final class ADSPRODUCTVSLIMITEDROLEMAPPINGS {
      public static final String TABLE = "ADSProductVsLimitedRoleMappings";
      public static final String LIMITED_ROLE_NAME = "LIMITED_ROLE_NAME";
      public static final String PRODUCT_ID = "PRODUCT_ID";
   }

   public static final class ADSTECHNICIANCOMPONENTROLES {
      public static final String TABLE = "ADSComponentRoles";
      public static final String COMPONENT_ROLE_ID = "COMPONENT_ROLE_ID";
      public static final String COMPONENT_ROLE_NAME = "COMPONENT_ROLE_NAME";
   }

   public static final class ADSTECHNICIANDELEGATIONS {
      public static final String TABLE = "ADSTechnicianDelegations";
      public static final String DELEGATION_ID = "DELEGATION_ID";
      public static final String DELEGATION_TYPE_ID = "DELEGATION_TYPE_ID";
      public static final String DELEGATION_ENTRY = "DELEGATION_ENTRY";
   }

   public static final class ADSTECHNICIANDELEGATIONSVSCOMPONENTROLES {
      public static final String TABLE = "ADSTechnicianDelegationsVsComponentRoles";
      public static final String TECHNICIAN_VS_DELEGATION_ID = "TECHNICIAN_VS_DELEGATION_ID";
      public static final String COMPONENT_ROLE_ID = "COMPONENT_ROLE_ID";
   }

   public static final class ADSTECHNICIANDELEGATIONVSPRODUCTS {
      public static final String TABLE = "ADSTechnicianDelegationVsProducts";
      public static final String DELEGATION_ID = "DELEGATION_ID";
      public static final String PRODUCT_ID = "PRODUCT_ID";
   }

   public static final class ADSTECHNICIANVSCOMPONENTROLES {
      public static final String TABLE = "ADSTechnicianVsComponentRoles";
      public static final String COMPONENT_ROLE_ID = "COMPONENT_ROLE_ID";
      public static final String TECHNICIAN_ID = "TECHNICIAN_ID";
   }

   public static final class ADSTECHNICIANVSDELEGATIONS {
      public static final String TABLE = "ADSTechnicianVsDelegations";
      public static final String TECHNICIAN_VS_DELEGATION_ID = "TECHNICIAN_VS_DELEGATION_ID";
      public static final String DELEGATION_ID = "DELEGATION_ID";
      public static final String TECHNICIAN_ID = "TECHNICIAN_ID";
   }

   public static final class ADSTECHNICIANVSPRODUCTS {
      public static final String TABLE = "ADSTechnicianVsProducts";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String TECHNICIAN_ID = "TECHNICIAN_ID";
      public static final String USER_ID = "USER_ID";
      public static final String TECHNICIAN_STATUS = "TECHNICIAN_STATUS";
   }
}
