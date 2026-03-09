package com.manageengine.ads.fw.common.search.constants;

public class TagConstants {
   public static final String TAG_ACTIONS = "TAG_ACTIONS";

   public static final class ADSTAGDETAIL {
      public static final String TABLE = "ADSTagDetails";
      public static final String TAGID = "TAGID";
      public static final String TAG_NAME = "TAG_NAME";
      public static final String TAG_CRITERIA = "TAG_CRITERIA";
      public static final String USER_ID = "USER_ID";
   }

   public static final class ADSTAGNOTE {
      public static final String TABLE = "ADSTagNote";
      public static final String NOTE_ID = "NOTE_ID";
      public static final String TAG_NOTE = "TAG_NOTE";
      public static final String ADDED_BY = "ADDED_BY";
      public static final String ADDED_ON = "ADDED_ON";
      public static final String TAGID = "TAGID";
      public static final String USER_ID = "USER_ID";
   }

   public static final class CriteriaConstants {
      public static final String LOGIC = "logic";
      public static final String IS_ARRAY = "isArr";
      public static final String CRITERIA = "crit";
      public static final String KEY = "key";
      public static final String VALUE = "value";
      public static final String CONDITION = "condi";
   }

   public static final class OPERATORS {
      public static final String EQUALS = "=";
      public static final String NOT_EQUALS = "!=";
      public static final String GREATER_THAN = ">";
      public static final String LESS_THAN = "<";
      public static final String STARTS_WITH = "starts with";
      public static final String ENDS_WITH = "ends with";
   }

   public static final class REQUEST {
      public static final String REQUEST = "REQUEST";
      public static final String OPERATION = "OPERATION";
      public static final String CIRTERIA = "CRITERIA";
      public static final String TABLE_NAME = "TABLE_NAME";
      public static final String COLUMN_NAME = "COLUMN_NAME";
      public static final String VALUE = "VALUE";
      public static final String NAME = "NAME";
      public static final String NOTE = "NOTE";
      public static final String TAG_ID = "TAG_ID";
      public static final String FIELD_NAME = "FIELD_NAME";
      public static final String FIELD_VALUE = "FIELD_VALUE";
      public static final String COMPARATOR = "COMPARATOR";
      public static final String ID = "ID";
   }

   public static final class RESPONSE {
      public static final String NAME = "NAME";
      public static final String ID = "ID";
      public static final String IS_EDITABLE = "IS_EDITABLE";
      public static final String TAG_NAME = "TAG_NAME";
      public static final String NOTES = "NOTES";
      public static final String NOTE = "NOTE";
      public static final String USER = "USER";
      public static final String NOTE_ID = "NOTE_ID";
      public static final String CRITERIA = "CRITERIA";
      public static final String FIELD = "FIELD";
      public static final String COMPARATOR = "COMPARATOR";
      public static final String NOTE_DETAILS = "NOTE_DETAILS";
      public static final String TAG = "TAG";
      public static final String TAGS = "TAGS";
      public static final String TAG_ALL_TAGS = "ALL_TAGS";
   }
}
