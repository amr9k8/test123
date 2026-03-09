package com.manageengine.ads.fw.authorization.authtoken;

import com.manageengine.ads.fw.util.StrUtil;
import java.sql.Timestamp;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

public class ADSAuthToken {
   private Long id;
   private String token;
   private Timestamp creationTime;
   private Timestamp expirationTime;
   private String scrambledToken;
   private Long accountId;
   private Timestamp lastAccessedTime = null;
   private Set<ADSAuthScope> scopes;
   private ADSAuthToken.TokenState tokenState = ADSAuthToken.TokenState.ACTIVE;
   private ADSAuthToken.TokenType tokenType;
   private Long productId;
   private boolean isFetched;

   public ADSAuthToken() {
      this.token = StrUtil.generateHash();
      long now = System.currentTimeMillis();
      this.creationTime = new Timestamp(now);
      this.tokenType = ADSAuthToken.TokenType.AUTH_TOKEN;
   }

   public ADSAuthToken(Set<ADSAuthScope> scopes, Timestamp expirationTime, Long accountId) {
      this();
      this.scrambledToken = this.token.substring(0, 4) + StringUtils.repeat("*", 20) + this.token.substring(this.token.length() - 4);
      this.scopes = scopes;
      this.setExpirationTime(expirationTime);
      this.accountId = accountId;
   }

   public boolean isValid() {
      boolean isValid = this.getId() != null && this.tokenState.equals(ADSAuthToken.TokenState.ACTIVE);
      if (isValid && this.accountId != null && !ADSAuthTokenHandler.getADSAuthTokenInterface().isAccountExists(this.accountId)) {
         this.setTokenState(ADSAuthToken.TokenState.REVOKED);
         this.setAccountId(0L);
         ADSAuthTokenHandler.setInstance(this);
         return false;
      } else {
         return isValid;
      }
   }

   public Long getId() {
      return this.id;
   }

   public void setId(Long id) {
      this.id = id;
   }

   public String getToken() {
      return this.token;
   }

   public void setToken(String token) {
      this.token = token;
   }

   public Timestamp getCreationTime() {
      return this.creationTime;
   }

   public void setCreationTime(Timestamp creationTime) {
      this.creationTime = creationTime;
   }

   public Timestamp getExpirationTime() {
      return this.expirationTime;
   }

   public void setExpirationTime(Timestamp expirationTime) {
      this.expirationTime = expirationTime;
   }

   public ADSAuthToken.TokenState getTokenState() {
      return this.tokenState;
   }

   public void setTokenState(ADSAuthToken.TokenState tokenState) {
      this.tokenState = tokenState;
   }

   public String getScrambledToken() {
      return this.scrambledToken;
   }

   public void setScrambledToken(String scrambledToken) {
      this.scrambledToken = scrambledToken;
   }

   public Long getAccountId() {
      return this.accountId;
   }

   public void setAccountId(Long accountId) {
      this.accountId = accountId;
   }

   public Set<ADSAuthScope> getScopes() {
      return this.scopes;
   }

   public void setScopes(Set<ADSAuthScope> scopes) {
      this.scopes = scopes;
   }

   public Timestamp getLastAccessedTime() {
      return this.lastAccessedTime;
   }

   public void setLastAccessedTime(Timestamp lastAccessedTime) {
      this.lastAccessedTime = lastAccessedTime;
   }

   public ADSAuthToken.TokenType getTokenType() {
      return this.tokenType;
   }

   public void setTokenType(ADSAuthToken.TokenType tokenType) {
      this.tokenType = tokenType;
   }

   public Long getProductId() {
      return this.productId;
   }

   public void setProductId(Long productId) {
      this.productId = productId;
   }

   public boolean isFetched() {
      return this.isFetched;
   }

   public void setFetched(boolean fetched) {
      this.isFetched = fetched;
   }

   @Override
   public boolean equals(Object token) {
      if (this == token) {
         return true;
      } else if (!(token instanceof ADSAuthToken)) {
         return false;
      } else {
         ADSAuthToken aToken = (ADSAuthToken)token;
         return super.equals(token) && this.scopes.equals(aToken.scopes);
      }
   }

   @Override
   public int hashCode() {
      return this.id.hashCode() + this.token.hashCode();
   }

   public static enum TokenState {
      ACTIVE,
      EXPIRED,
      REVOKED,
      REVOKED_AND_EXPIRED;

      public boolean isExpired() {
         return this.equals(EXPIRED) || this.equals(REVOKED_AND_EXPIRED);
      }

      public boolean isRevoked() {
         return this.equals(REVOKED) || this.equals(REVOKED_AND_EXPIRED);
      }

      public int getValue() {
         switch (this) {
            case ACTIVE:
               return 0;
            case EXPIRED:
               return 1;
            case REVOKED:
               return 2;
            case REVOKED_AND_EXPIRED:
               return 3;
            default:
               return -1;
         }
      }

      public static ADSAuthToken.TokenState getInstance(int state) {
         switch (state) {
            case 0:
               return ACTIVE;
            case 1:
               return EXPIRED;
            case 2:
               return REVOKED;
            case 3:
               return REVOKED_AND_EXPIRED;
            default:
               return null;
         }
      }
   }

   public static enum TokenType {
      AUTH_TOKEN,
      REFRESH_TOKEN,
      ACCESS_TOKEN;

      public int getValue() {
         switch (this) {
            case AUTH_TOKEN:
               return 0;
            case REFRESH_TOKEN:
               return 1;
            case ACCESS_TOKEN:
               return 2;
            default:
               return -1;
         }
      }

      public static ADSAuthToken.TokenType getInstance(int type) {
         switch (type) {
            case 0:
               return AUTH_TOKEN;
            case 1:
               return REFRESH_TOKEN;
            case 2:
               return ACCESS_TOKEN;
            default:
               return null;
         }
      }
   }
}
