package com.manageengine.ads.fw.common.table.bean;

import java.io.Serializable;

public class ADSSortObject implements Serializable {
   private static final long serialVersionUID = -1L;
   private String field;
   private Boolean isAscending;

   public ADSSortObject() {
      this(null, true);
   }

   public ADSSortObject(String field, Boolean isAscending) {
      this.field = field;
      this.setIsAscending(isAscending);
   }

   public String getField() {
      return this.field;
   }

   public void setField(String field) {
      this.field = field;
   }

   public Boolean getIsAscending() {
      return this.isAscending;
   }

   public void setIsAscending(Boolean isAscending) {
      this.isAscending = isAscending;
   }
}
