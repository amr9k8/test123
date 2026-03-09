package com.manageengine.ads.fw.common.search.constants;

public class SearchTableConstants {
   public static final class ADSLOGTYPEVSFIELDVSUSER {
      public static final String TABLE = "ADSLogTypeVsFieldVsUser";
      public static final String ID = "ID";
      public static final String USER_ID = "USER_ID";
      public static final String MAP_ID = "MAP_ID";
      public static final String ORDER = "PRIORITY";
   }

   public static final class ADSSAVEDSEARCHDELEGATIONS {
      public static final String TABLE = "ADSSavedSearchDelegations";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String SHARED_BY = "SHARED_BY";
      public static final String USER_ID = "USER_ID";
      public static final String SID = "SAVEDSEARCH_ID";
      public static final String ROLE_ID = "ROLE_ID";
      public static final String IS_SHARED = "IS_SHARED";
   }

   public static final class ADSSAVEDSEARCHES {
      public static final String TABLE = "ADSSavedSearches";
      public static final String SID = "SAVEDSEARCH_ID";
      public static final String SEARCH_NAME = "SEARCH_NAME";
      public static final String CRITERIA_TYPE = "CRITERIA_TYPE";
      public static final String CRITERIA = "CRITERIA";
      public static final String TYPE = "TYPE";
      @Deprecated
      public static final String USER_ID = "USER_ID";

      public static final class SEARCHTYPE {
         public static final int SAVESEARCH = 1;
      }
   }

   public static final class ADSSAVEDSEARCHLOGTYPES {
      public static final String TABLE = "ADSSavedSearchLogTypes";
      public static final String ID = "SS_VS_LOGTYPE_ID";
      public static final String SID = "SAVEDSEARCH_ID";
      public static final String LOGTYPE_ID = "LOGTYPE_ID";
   }

   public static final class ADSSAVEDSEARCHLOGTYPESVSFIELDS {
      public static final String TABLE = "ADSSavedSearchLogTypesVsFields";
      public static final String ID = "SS_VS_FIELD_ID";
      public static final String SID = "SAVEDSEARCH_ID";
      public static final String MAP_ID = "MAP_ID";
      public static final String ORDER = "PRIORITY";
   }

   public static final class ADSSAVEDSEARCHPREFERENCES {
      public static final String TABLE = "ADSSavedSearchPreferences";
      public static final String SS_PREFERENCES_ID = "SS_PREFERENCES_ID";
      public static final String KEY = "KEY";
      public static final String VALUE = "VALUE";
      public static final String SAVEDSEARCH_ID = "SAVEDSEARCH_ID";

      public static enum KEYS {
         SHOW_GRAPH,
         GRAPH_VIEW_TYPE,
         GRAPH_TYPE,
         GRAPH_COLOR,
         FROM_TIME,
         TO_TIME;
      }
   }

   public static final class ADSSEARCHPREFERENCES {
      public static final String TABLE = "ADSSearchPreferences";
      public static final String SEARCH_PREFERENCE_ID = "SEARCH_PREFERENCE_ID";
      public static final String KEY = "KEY";
      public static final String VALUE = "VALUE";
      public static final String USER_ID = "USER_ID";

      public static enum KEYS {
         SHOW_GRAPH("ads.search.preference.show_graph"),
         GRAPH_VIEW_TYPE("ads.search.preference.graph_view_type"),
         GRAPH_TYPE("ads.search.preference.graph_type"),
         GRAPH_COLOR("ads.search.preference.graph_color");

         private String preferenceName;

         private KEYS(String preferenceName) {
            this.preferenceName = preferenceName;
         }

         public String getPreferenceName() {
            return this.preferenceName;
         }
      }
   }

   public static final class ADSSEARCHUSERNOTIFICATION {
      public static final String TABLE = "ADSSearchUserNotifications";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String USER_ID = "USER_ID";
      public static final String ACTION_NAME = "ACTION_NAME";
      public static final String ACTION_PARAMS = "ACTION_PARAMS";
      public static final String ACTION_TEXT = "ACTION_TEXT";
      public static final String MESSAGE = "MESSAGE";
      public static final String MESSAGE_PARAMS = "MESSAGE_PARAMS";
   }
}
