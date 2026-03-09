package com.adventnet.ds.query;

import java.util.Locale;
import java.util.Objects;

public class LocaleColumn extends Column {
   private Locale locale = null;
   private Column column;

   public LocaleColumn(Column column, Locale locale) {
      this.locale = locale;
      this.column = column;
   }

   @Override
   public Column getColumn() {
      return this.column;
   }

   @Override
   public int getType() {
      return this.column.getType();
   }

   public Locale getLocale() {
      return this.locale;
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == this) {
         return true;
      } else if (!(obj instanceof LocaleColumn)) {
         return false;
      } else {
         LocaleColumn lc = (LocaleColumn)obj;
         return super.equals(obj) && Objects.equals(this.column, lc.column) && Objects.equals(this.locale, lc.locale);
      }
   }

   @Override
   public int hashCode() {
      return super.hashCode() + Objects.hash(this.locale, this.column);
   }
}
