package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.type.def.TypeDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class AllowedOperators {
   private static final Set<TypeDefinition.TYPE> NUMERIC = new HashSet<>(
      Arrays.asList(
         TypeDefinition.TYPE.SHORT,
         TypeDefinition.TYPE.INT,
         TypeDefinition.TYPE.LONG,
         TypeDefinition.TYPE.FLOAT,
         TypeDefinition.TYPE.DOUBLE,
         TypeDefinition.TYPE.BIGINT
      )
   );
   private static Map<TypeDefinition.TYPE, Set<OPERATOR>> matchOperators = new HashMap<>();
   private static Map<TypeDefinition.TYPE, Set<OPERATOR>> monitorOperators = new HashMap<>();
   private static Map<TypeDefinition.TYPE, Set<OPERATOR>> blockOperators = new HashMap<>();

   private static void put(Map<TypeDefinition.TYPE, Set<OPERATOR>> typeVsOperators, Set<TypeDefinition.TYPE> types, Set<OPERATOR> allowedOperators) {
      for (TypeDefinition.TYPE type : types) {
         typeVsOperators.put(type, allowedOperators);
      }
   }

   private static void put(
      Map<TypeDefinition.TYPE, Set<OPERATOR>> typeVsOperators, TypeDefinition.TYPE type, Set<OPERATOR> allowedOperatorsSet, OPERATOR operator
   ) {
      Set<OPERATOR> allowedOperators = new HashSet<>(allowedOperatorsSet);
      allowedOperators.add(operator);
      typeVsOperators.put(type, allowedOperators);
   }

   private static void put(Map<TypeDefinition.TYPE, Set<OPERATOR>> typeVsOperators, TypeDefinition.TYPE type, Set<OPERATOR>... allowedOperatorsArr) {
      Set<OPERATOR> allowedOperators = new HashSet<>();

      for (Set<OPERATOR> allowedOperatorSet : allowedOperatorsArr) {
         allowedOperators.addAll(allowedOperatorSet);
      }

      typeVsOperators.put(type, allowedOperators);
   }

   public static boolean isAllowedBlockOperator(TypeDefinition.TYPE type, OPERATOR operator) {
      Set<OPERATOR> allowedOperators = getBlockOperators(type);
      return allowedOperators == null ? false : allowedOperators.contains(operator);
   }

   public static Set<OPERATOR> getBlockOperators(TypeDefinition.TYPE type) {
      return blockOperators.get(type);
   }

   public static boolean isAllowedMatchOperator(TypeDefinition.TYPE type, OPERATOR operator) {
      Set<OPERATOR> allowedOperators = getMatchOperators(type);
      return allowedOperators == null ? false : allowedOperators.contains(operator);
   }

   public static Set<OPERATOR> getMatchOperators(TypeDefinition.TYPE type) {
      return matchOperators.get(type);
   }

   public static boolean isAllowedMonitorOperator(TypeDefinition.TYPE type, OPERATOR operator) {
      Set<OPERATOR> allowedOperators = getMonitorOperators(type);
      return allowedOperators == null ? false : allowedOperators.contains(operator);
   }

   public static Set<OPERATOR> getMonitorOperators(TypeDefinition.TYPE type) {
      return monitorOperators.get(type);
   }

   static {
      Set<OPERATOR> fullMatchOperators = new HashSet<>();
      fullMatchOperators.add(OPERATOR.EQUAL_TO);
      fullMatchOperators.add(OPERATOR.IN);
      fullMatchOperators.add(OPERATOR.REGEX_MATCH);
      Set<OPERATOR> partialMatchOperators = new HashSet<>(fullMatchOperators);
      partialMatchOperators.add(OPERATOR.CONTAINS);
      partialMatchOperators.add(OPERATOR.STARTS_WITH);
      partialMatchOperators.add(OPERATOR.ENDS_WITH);
      put(blockOperators, TypeDefinition.TYPE.STRING, fullMatchOperators, partialMatchOperators);
      put(blockOperators, NUMERIC, new HashSet<>(Arrays.asList(OPERATOR.EQUAL_TO, OPERATOR.IN)));
      put(blockOperators, TypeDefinition.TYPE.DOMAIN, fullMatchOperators, OPERATOR.CONTAINS);
      put(blockOperators, TypeDefinition.TYPE.IP, fullMatchOperators, OPERATOR.CONTAINS);
   }
}
