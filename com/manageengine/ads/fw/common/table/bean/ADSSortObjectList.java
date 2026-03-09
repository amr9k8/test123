package com.manageengine.ads.fw.common.table.bean;

import java.io.Serializable;
import java.util.ArrayList;

public class ADSSortObjectList extends ArrayList<ADSSortObject> implements Serializable {
   private static final long serialVersionUID = 1L;

   public boolean add(String field, Boolean isAscending) {
      return super.add(new ADSSortObject(field, isAscending));
   }

   public String[] getFieldArray() {
      String[] fields = new String[super.size()];

      for (int i = 0; i < super.size(); i++) {
         ADSSortObject adsSortObject = (ADSSortObject)super.get(i);
         fields[i] = adsSortObject.getField();
      }

      return fields;
   }
}
