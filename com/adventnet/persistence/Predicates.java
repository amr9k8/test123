package com.adventnet.persistence;

import com.adventnet.ds.query.Criteria;
import java.util.Objects;
import java.util.function.Predicate;
import lombok.NonNull;

public final class Predicates {
   public static Predicate<Row> matcher(@NonNull Criteria criteria) {
      Objects.requireNonNull(criteria, "criteria is marked non-null but is null");
      return criteria::matches;
   }

   public static Predicate<Row> rowValidatedMatcher(@NonNull Criteria criteria) {
      Objects.requireNonNull(criteria, "criteria is marked non-null but is null");
      return row -> {
         try {
            row.validate();
            return criteria.matches(row);
         } catch (DataAccessException var3) {
            throw new IllegalArgumentException(var3.getMessage(), var3);
         }
      };
   }

   public static Predicate<Row> matcher(@NonNull Row condition) {
      Objects.requireNonNull(condition, "condition is marked non-null but is null");
      return row -> {
         try {
            return PersistenceUtil.match(row, condition);
         } catch (DataAccessException var3) {
            throw new IllegalArgumentException(var3.getMessage(), var3);
         }
      };
   }

   public static Predicate<Row> rowValidatedMatcher(@NonNull Row condition) {
      Objects.requireNonNull(condition, "condition is marked non-null but is null");
      return row -> {
         try {
            row.validate();
            return PersistenceUtil.match(row, condition);
         } catch (DataAccessException var3) {
            throw new IllegalArgumentException(var3.getMessage(), var3);
         }
      };
   }

   private Predicates() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
