package com.zoho.waf.agent.resource.protection.sqli;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.resource.protection.ResourceAccessProtector;
import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.agent.resource.protection.sqli.util.SQLQueryUtil;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.resource.DBResourceAccessEvent;
import com.zoho.waf.core.event.resource.ResourceAccessEvent;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class SQLInjectionProtector extends ResourceAccessProtector<String, SQLError> {
   public static final Map<String, SQLInjectionProtector.SUSPICIOUS_SQL_ERROR> ERROR_NO_TO_SUSPICIOUS_ERROR_MAP = Arrays.asList(
         SQLInjectionProtector.SUSPICIOUS_SQL_ERROR.values()
      )
      .stream()
      .collect(Collectors.toMap(SQLInjectionProtector.SUSPICIOUS_SQL_ERROR::getErrorCode, Function.identity()));

   public SQLInjectionProtector(WAFAgentProxy agentProxy, ResourceAttackProtection sqlInjectionProtection, String query) throws AttackProtectionException {
      super(agentProxy, sqlInjectionProtection, query);
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.SQL_INJECTION;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.SQL_INJECTION_ATTACK_BLOCKED;
   }

   protected boolean isSuspiciousError(SQLError error) {
      return super.isSuspiciousError(error) && this.suspiciousSQLError(error.getErrorCode(), error.getErrorMessage());
   }

   private boolean suspiciousSQLError(String errorCode, String errorMessage) {
      SQLInjectionProtector.SUSPICIOUS_SQL_ERROR suspiciousSQLError = ERROR_NO_TO_SUSPICIOUS_ERROR_MAP.get(errorCode);
      if (suspiciousSQLError != null) {
         Set<Pattern> messagePatterns = suspiciousSQLError.getErrorMessagePatterns();
         Pattern matchedPattern = this.matchSQLMessage(messagePatterns, errorMessage);
         if (matchedPattern != null) {
            return true;
         }
      }

      return false;
   }

   private Pattern matchSQLMessage(Set<Pattern> patterns, String sqlMessage) {
      for (Pattern pattern : patterns) {
         if (pattern.matcher(sqlMessage).find()) {
            return pattern;
         }
      }

      return null;
   }

   protected AttackProtector<String, ResourceAccessEvent>.PayloadPresentStrategy<String> getPayloadPresentBasedAttackFinderStategry(String query) {
      return new AttackProtector<String, ResourceAccessEvent>.PayloadPresentStrategy<String>(this.getDetectedAttacksAtSource(), query) {
         protected boolean resourceCarriesPayload(String query, String payload) {
            return query.contains(payload);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected boolean resourceCarriesPayload(Object var1, String var2) {
            return this.resourceCarriesPayload((String)var1, var2);
         }
      };
   }

   protected AttackProtector<String, ResourceAccessEvent>.AttackTaintStrategy<String> getTaintBasedAttackFinderStrategy(String query) {
      return new AttackProtector<String, ResourceAccessEvent>.AttackTaintStrategy<String>(query) {
         protected Collection<Attack> getAttackTaintsFromResource(String query) {
            return SQLInjectionProtector.this.getAttackTaintsFromObject(query);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected Collection getAttackTaintsFromResource(Object var1) {
            return this.getAttackTaintsFromResource((String)var1);
         }
      };
   }

   protected DBResourceAccessEvent newAttackEventOnBeforeExecution(Attack attack, String query) {
      return new DBResourceAccessEvent("SQL Injection Attack", attack, SQLQueryUtil.removeLiterals(query), (ResourceAccessEvent.RESOURCE_ACCESS_STATUS)null);
   }

   protected DBResourceAccessEvent newAttackAttemptEventOnAfterExecution(Attack attack, String query) {
      return new DBResourceAccessEvent("SQL Injection Attempt", attack, SQLQueryUtil.removeLiterals(query), ResourceAccessEvent.RESOURCE_ACCESS_STATUS.SUCCESS);
   }

   protected DBResourceAccessEvent newAttackAttemptEventOnAfterExecution(Attack attack, String query, SQLError sqlError) {
      return new DBResourceAccessEvent("SQL Injection Attempt", attack, SQLQueryUtil.removeLiterals(query), sqlError.getErrorCode(), sqlError.getErrorMessage());
   }

   protected DBResourceAccessEvent newAttackEventOnAfterExecution(Attack attack, String query) {
      return new DBResourceAccessEvent("SQL Injection Attack", attack, SQLQueryUtil.removeLiterals(query), ResourceAccessEvent.RESOURCE_ACCESS_STATUS.SUCCESS);
   }

   protected DBResourceAccessEvent newAttackEventOnAfterExecution(Attack attack, String query, SQLError sqlError) {
      return new DBResourceAccessEvent("SQL Injection Attack", attack, SQLQueryUtil.removeLiterals(query), sqlError.getErrorCode(), sqlError.getErrorMessage());
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnAfterExecution(Attack var1, Object var2, Object var3) {
      return this.newAttackEventOnAfterExecution(var1, (String)var2, (SQLError)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnAfterExecution(Attack var1, Object var2) {
      return this.newAttackEventOnAfterExecution(var1, (String)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackAttemptEventOnAfterExecution(Attack var1, Object var2, Object var3) {
      return this.newAttackAttemptEventOnAfterExecution(var1, (String)var2, (SQLError)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackAttemptEventOnAfterExecution(Attack var1, Object var2) {
      return this.newAttackAttemptEventOnAfterExecution(var1, (String)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnBeforeExecution(Attack var1, Object var2) {
      return this.newAttackEventOnBeforeExecution(var1, (String)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected boolean isSuspiciousError(Object var1) {
      return this.isSuspiciousError((SQLError)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.AttackTaintStrategy getTaintBasedAttackFinderStrategy(Object var1) {
      return this.getTaintBasedAttackFinderStrategy((String)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.PayloadPresentStrategy getPayloadPresentBasedAttackFinderStategry(Object var1) {
      return this.getPayloadPresentBasedAttackFinderStategry((String)var1);
   }

   private static enum SUSPICIOUS_SQL_ERROR {
      SYNTAX_ERROR("1064", ".* near '.*' at line \\d*"),
      UNKNOWN_COLUMN_ERROR("1054", "Unknown column '.*' in 'order clause'", "Unknown column '.*' in 'group statement'"),
      COLUMN_COUNT_MISMATCH("1222", "The used SELECT statements have a different number of columns"),
      OPERATION_COLUMN_COUNT_MISMATCH("1241", "Operand should contain \\d* column\\(s\\)");

      private String errorCode;
      private Set<Pattern> errorMessagePatterns;

      private SUSPICIOUS_SQL_ERROR(String errorCode, String... patterns) {
         this.errorCode = errorCode;
         this.errorMessagePatterns = Arrays.asList(patterns).stream().map(Pattern::compile).collect(Collectors.toSet());
      }

      public String getErrorCode() {
         return this.errorCode;
      }

      public Set<Pattern> getErrorMessagePatterns() {
         return this.errorMessagePatterns;
      }

      // $VF: synthetic method
      private static SQLInjectionProtector.SUSPICIOUS_SQL_ERROR[] $values() {
         return new SQLInjectionProtector.SUSPICIOUS_SQL_ERROR[]{SYNTAX_ERROR, UNKNOWN_COLUMN_ERROR, COLUMN_COUNT_MISMATCH, OPERATION_COLUMN_COUNT_MISMATCH};
      }
   }
}
