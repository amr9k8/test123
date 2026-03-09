package com.manageengine.ads.fw.common.exception;

public interface ErrorModules {
   String INTERNAL_ERRORS = "000000";
   String COMMON_ERRORS = "000001";
   String ZAPP_ERRORS = "000010";
   String APF_COMMON_ERRORS = "000101";
   String PM_COMMON_ERRORS = "000201";
   String ID360_COMMON_ERRORS = "090000";
   String LOG360CLOUD_COMMON_ERRORS = "100010";

   public interface ProductIds {
      String ADS_MAIN = "0000";
      String ADS_APF = "0001";
      String ADS_PM = "0002";
      String ID360 = "0900";
      String LOG360 = "1000";
   }
}
