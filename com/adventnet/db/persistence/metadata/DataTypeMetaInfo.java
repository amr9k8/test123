package com.adventnet.db.persistence.metadata;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.persistence.DataAccessException;
import java.util.List;

public interface DataTypeMetaInfo {
   default void validate(Object value) {
   }

   default void validateInsertQuery(InsertQueryImpl.Condition condition, Object value) {
   }

   default void validate(Object value, int maxLength, int precision) throws DataAccessException {
      ColumnDefinition cd = new ColumnDefinition();
      cd.setMaxLength(maxLength);
      cd.setPrecision(precision);
      this.validate(value, cd);
   }

   @Deprecated
   default void validate(Object value, ColumnDefinition colDefn) {
      throw new UnsupportedOperationException("validate function should be implemented datatype specific.");
   }

   default Object convert(Object value) {
      return this.convert(String.valueOf(value));
   }

   Object convert(String var1);

   default void validateAllowedValues(AllowedValues allowedValue) {
      allowedValue.validate();
   }

   default void validateValueForAllowedValues(AllowedValues allowedValue, Object value) {
      allowedValue.validateValue(value);
   }

   void validateCriteriaInput(Column var1, Object var2, int var3, boolean var4);

   @Deprecated
   default boolean matches(int comparator, Object lhsValue, Object rhsValue) {
      throw new UnsupportedOperationException("Matches function should be implemented datatype specific.");
   }

   default boolean matches(int comparator, Object lhsValue, Object rhsValue, boolean caseSensitive) {
      return this.matches(comparator, lhsValue, rhsValue);
   }

   default boolean isEncrypted() {
      return false;
   }

   default boolean processInput() {
      return true;
   }

   default boolean processCheckConstraint() {
      return false;
   }

   default int getMaxLength(int maxLength) {
      return maxLength;
   }

   default int getPrecision(int precision) {
      return precision;
   }

   default Object getValueHolder() {
      return new DataTypeMetaInfo.ValueHolder();
   }

   default boolean isReferenceable() {
      return true;
   }

   default List<String> referenceableTypes() {
      return null;
   }

   default boolean isPartialIndexSupported() {
      return false;
   }

   default Object transformValueForCriteriaMatches(Column column, Object value, int comparator, boolean caseSensitive) {
      return value;
   }

   default Object transformValueForCriteriaQuery(Column column, Object value, int comparator, boolean caseSensitive) {
      return value;
   }

   default Object[] createDataTypeArray(int length) {
      return new Object[length];
   }

   public static class ValueHolder {
   }
}
