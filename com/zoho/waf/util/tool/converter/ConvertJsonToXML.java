package com.zoho.waf.util.tool.converter;

import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.xml.DOMParserAPI;
import java.io.StringWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class ConvertJsonToXML {
   private final Logger logger = Logger.getLogger(ConvertJsonToXML.class.getName());
   private Document doc;
   private JSONObject jsonObj;
   private Element policies_ele;

   public ConvertJsonToXML(JSONObject obj) {
      try {
         DocumentBuilder docBuilder = DOMParserAPI.getDocumentBuilder();
         this.doc = docBuilder.newDocument();
         this.jsonObj = obj;
      } catch (Exception var3) {
         this.logger.log(Level.WARNING, var3.getMessage());
      }
   }

   private void createChildXML(JSONObject child, String tagName, Element parent_ele) {
      try {
         Element attr_ele = this.doc.createElement(tagName);
         parent_ele.appendChild(attr_ele);

         for (String childName : child.keySet()) {
            if (childName.equals("operator")) {
               attr_ele.setAttribute(childName, StringUtil.toLowerCase(child.get(childName).toString()));
            } else {
               attr_ele.setAttribute(childName, child.optString(childName));
            }
         }
      } catch (Exception var7) {
         this.logger.log(Level.WARNING, var7.getMessage());
      }
   }

   private void createChildXML(JSONArray child, String parentTag, String childTag, String attribute, Element grandParent_ele) {
      try {
         Element parent_ele = this.doc.createElement(parentTag);
         grandParent_ele.appendChild(parent_ele);

         for (int j = 0; j < child.length(); j++) {
            Element child_ele = this.doc.createElement(childTag);
            parent_ele.appendChild(child_ele);
            child_ele.setAttribute(attribute, child.optString(j));
         }
      } catch (Exception var9) {
         this.logger.log(Level.WARNING, var9.getMessage());
      }
   }

   private void createConfigXML(JSONObject confObj, Element parent_ele) {
      if (confObj.length() > 0) {
         Element conf_ele = this.doc.createElement("configurations");
         parent_ele.appendChild(conf_ele);
         Element conf_item_ele = this.doc.createElement("configuration");

         for (String confName : confObj.keySet()) {
            conf_item_ele = this.doc.createElement("configuration");
            conf_ele.appendChild(conf_item_ele);

            try {
               conf_item_ele.setAttribute("name", confObj.getJSONObject(confName).optString("name"));
               conf_item_ele.setAttribute("value", confObj.getJSONObject(confName).optString("value"));
            } catch (Exception var8) {
               this.logger.log(Level.WARNING, var8.getMessage());
            }
         }
      }
   }

   private void createCssPropertyXML(JSONArray property, Element parent_ele) {
      try {
         for (int i = 0; i < property.length(); i++) {
            Element property_ele = this.doc.createElement("property");
            parent_ele.appendChild(property_ele);
            if (property.getJSONObject(i).has("name")) {
               property_ele.setAttribute("name", property.getJSONObject(i).optString("name"));
            }

            if (property.getJSONObject(i).has("type")) {
               property_ele.setAttribute("type", property.getJSONObject(i).optString("type"));
            }

            if (property.getJSONObject(i).has("category")) {
               JSONArray temp = property.getJSONObject(i).getJSONArray("category");
               this.createChildXML(temp, "category-list", "category", "value", property_ele);
            }

            if (property.getJSONObject(i).has("policy")) {
               JSONArray temp = property.getJSONObject(i).getJSONArray("policy");
               this.createChildXML(temp, "regexp-list", "regexp", "policy", property_ele);
            }

            if (property.getJSONObject(i).has("shorthand")) {
               JSONArray temp = property.getJSONObject(i).getJSONArray("shorthand");
               this.createChildXML(temp, "shorthand-list", "shorthand", "name", property_ele);
            }

            if (property.getJSONObject(i).has("value")) {
               JSONArray temp = property.getJSONObject(i).getJSONArray("value");
               this.createChildXML(temp, "literal-list", "literal", "value", property_ele);
            }
         }
      } catch (Exception var6) {
         this.logger.log(Level.WARNING, var6.getMessage());
      }
   }

   private void createCssSelectorXML(JSONArray selector, Element parent_ele) {
      try {
         for (int i = 0; i < selector.length(); i++) {
            Element selector_ele = this.doc.createElement("selector");
            parent_ele.appendChild(selector_ele);
            if (selector.getJSONObject(i).has("type")) {
               selector_ele.setAttribute("type", selector.getJSONObject(i).optString("type"));
            }

            if (selector.getJSONObject(i).has("regex-pattern")) {
               JSONArray temp = selector.getJSONObject(i).getJSONArray("regex-pattern");
               this.createChildXML(temp, "regexp-list", "regexp", "value", selector_ele);
            }

            if (selector.getJSONObject(i).has("value")) {
               JSONArray temp = selector.getJSONObject(i).getJSONArray("value");
               this.createChildXML(temp, "literal-list", "literal", "value", selector_ele);
            }
         }
      } catch (Exception var6) {
         this.logger.log(Level.WARNING, var6.getMessage());
      }
   }

   private void createCssXml() {
      try {
         JSONObject cssObj = this.jsonObj.getJSONObject("POLICIES").getJSONObject("CSS").getJSONObject("css-default-policy");
         Element css_ele = this.doc.createElement("css-policy");
         this.policies_ele.appendChild(css_ele);
         css_ele.setAttribute("name", "css-default-policy");
         if (cssObj.has("CONFIGURATION")) {
            this.createConfigXML(cssObj.getJSONObject("CONFIGURATION"), css_ele);
         }

         if (cssObj.has("POLICIES")) {
            this.createPoliciesXML(cssObj.getJSONObject("POLICIES"), cssObj.optJSONObject("POLICIES_REF"), css_ele);
         } else {
            this.createPoliciesRefXML(cssObj.optJSONObject("POLICIES_REF"), css_ele);
         }

         if (cssObj.has("RULE")) {
            Element css_inner_ele = this.doc.createElement("css");
            css_ele.appendChild(css_inner_ele);
            if (cssObj.getJSONObject("RULE").has("property")) {
               this.createCssPropertyXML(cssObj.getJSONObject("RULE").getJSONArray("property"), css_inner_ele);
            }

            if (cssObj.getJSONObject("RULE").has("selector")) {
               this.createCssSelectorXML(cssObj.getJSONObject("RULE").getJSONArray("selector"), css_inner_ele);
            }
         }
      } catch (Exception var4) {
         this.logger.log(Level.WARNING, var4.getMessage());
      }
   }

   private void createHtmlAttributeDefXML(JSONObject attrObj, Element parent_ele) {
      try {
         for (String attrName : attrObj.keySet()) {
            Element attr_ele = this.doc.createElement("attribute-policy");
            parent_ele.appendChild(attr_ele);
            JSONObject attrItem = attrObj.getJSONObject(attrName);
            attr_ele.setAttribute("name", attrItem.optString("name"));
            JSONObject attrItemRule = attrItem.getJSONObject("RULE");

            for (String attrRuleName : attrItemRule.keySet()) {
               switch (attrRuleName) {
                  case "action":
                  case "name":
                  case "type":
                     attr_ele.setAttribute(attrRuleName, attrItemRule.optString(attrRuleName));
                     break;
                  case "operator":
                     attr_ele.setAttribute(attrRuleName, StringUtil.toLowerCase(attrItemRule.optString(attrRuleName)));
                     break;
                  case "policy":
                     this.createChildXML(attrItemRule.getJSONArray(attrRuleName), "regexp-list", "regexp", "policy", attr_ele);
                     break;
                  case "regex-pattern":
                     this.createChildXML(attrItemRule.getJSONArray(attrRuleName), "regexp-list", "regexp", "value", attr_ele);
                     break;
                  case "value":
                     this.createChildXML(attrItemRule.getJSONArray(attrRuleName), "literal-list", "literal", "value", attr_ele);
                     break;
                  case "NAME":
                     this.createChildXML(attrItemRule.getJSONObject(attrRuleName), "name", attr_ele);
                     break;
                  case "VALUE":
                     this.createChildXML(attrItemRule.getJSONObject(attrRuleName), "value", attr_ele);
               }
            }
         }
      } catch (Exception var12) {
         this.logger.log(Level.WARNING, var12.getMessage());
      }
   }

   private void createHtmlAttributeRefXml(JSONArray tagArr, Element parent_ele) {
      try {
         for (int i = 0; i < tagArr.length(); i++) {
            Element attr_ele = this.doc.createElement("attribute");
            parent_ele.appendChild(attr_ele);
            JSONObject attrObj = tagArr.getJSONObject(i);

            for (String attrName : attrObj.keySet()) {
               try {
                  switch (attrName) {
                     case "action":
                     case "name":
                     case "type":
                        attr_ele.setAttribute(attrName, attrObj.optString(attrName));
                        break;
                     case "operator":
                        attr_ele.setAttribute(attrName, StringUtil.toLowerCase(attrObj.optString(attrName)));
                        break;
                     case "policy":
                        if (attrObj.optJSONArray("policy") == null) {
                           attr_ele.setAttribute(attrName, attrObj.optString(attrName));
                        } else {
                           this.createChildXML(attrObj.getJSONArray("policy"), "regexp-list", "regexp", "policy", attr_ele);
                        }
                        break;
                     case "value":
                        if (attrObj.optJSONArray("value") == null) {
                           attr_ele.setAttribute(attrName, attrObj.optString(attrName));
                        } else {
                           this.createChildXML(attrObj.getJSONArray("value"), "literal-list", "literal", "value", attr_ele);
                        }
                  }
               } catch (Exception var10) {
                  this.logger.log(Level.WARNING, var10.getMessage());
               }
            }
         }
      } catch (Exception var11) {
         this.logger.log(Level.WARNING, var11.getMessage());
      }
   }

   private void createHtmlTagXML(JSONArray tagArr, Element parent_ele) {
      try {
         for (int i = 0; i < tagArr.length(); i++) {
            Element tag_ele = this.doc.createElement("tag");
            parent_ele.appendChild(tag_ele);
            JSONObject tagObj = tagArr.getJSONObject(i);

            for (String tagName : tagObj.keySet()) {
               switch (tagName) {
                  case "action":
                  case "name":
                  case "operator":
                  case "_c_allow_emptytag":
                     tag_ele.setAttribute(tagName, tagObj.optString(tagName));
                     break;
                  case "attributes":
                     this.createHtmlAttributeRefXml(tagObj.getJSONArray("attributes"), tag_ele);
               }
            }
         }
      } catch (Exception var10) {
         this.logger.log(Level.WARNING, var10.getMessage());
      }
   }

   private void createHtmlXML() {
      try {
         for (String htmlName : this.jsonObj.getJSONObject("POLICIES").getJSONObject("HTML").keySet()) {
            JSONObject htmlObj = this.jsonObj.getJSONObject("POLICIES").getJSONObject("HTML").getJSONObject(htmlName);
            Element html_ele = this.doc.createElement("html-policy");
            this.policies_ele.appendChild(html_ele);
            if (htmlObj.has("name")) {
               html_ele.setAttribute("name", htmlObj.optString("name"));
            }

            if (htmlObj.has("CONFIGURATION")) {
               this.createConfigXML(htmlObj.getJSONObject("CONFIGURATION"), html_ele);
            }

            if (htmlObj.has("POLICIES")) {
               this.createPoliciesXML(htmlObj.getJSONObject("POLICIES"), htmlObj.optJSONObject("POLICIES_REF"), html_ele);
            } else {
               this.createPoliciesRefXML(htmlObj.optJSONObject("POLICIES_REF"), html_ele);
            }

            if (htmlObj.has("RULE")) {
               Element html_inner_ele = this.doc.createElement("html");
               html_ele.appendChild(html_inner_ele);
               Element tags_ele = this.doc.createElement("tags");
               html_inner_ele.appendChild(tags_ele);
               if (htmlObj.getJSONObject("RULE").has("tagrules")) {
                  this.createHtmlTagXML(htmlObj.getJSONObject("RULE").getJSONArray("tagrules"), tags_ele);
               }

               if (htmlObj.getJSONObject("RULE").has("attributes")) {
                  this.createHtmlAttributeRefXml(htmlObj.getJSONObject("RULE").getJSONArray("attributes"), tags_ele);
               }
            }
         }
      } catch (Exception var7) {
         this.logger.log(Level.WARNING, var7.getMessage());
      }
   }

   private void createHttpHeaderXML(JSONArray httpArr, Element parent_ele) {
      try {
         Element httpArr_ele = this.doc.createElement("headers");
         parent_ele.appendChild(httpArr_ele);

         for (int i = 0; i < httpArr.length(); i++) {
            Element tag_ele = this.doc.createElement("header");
            httpArr_ele.appendChild(tag_ele);
            JSONObject tagObj = httpArr.getJSONObject(i);

            for (String tagAttrName : tagObj.keySet()) {
               try {
                  switch (tagAttrName) {
                     case "action":
                     case "name":
                     case "pattern":
                     case "policy":
                     case "secret":
                     case "type":
                        tag_ele.setAttribute(tagAttrName, tagObj.get(tagAttrName).toString());
                        break;
                     case "pre-operations":
                        Element pre_ele = this.doc.createElement("pre-operations");
                        tag_ele.appendChild(pre_ele);

                        for (int j = 0; j < tagObj.getJSONArray(tagAttrName).length(); j++) {
                           this.createChildXML(tagObj.getJSONArray(tagAttrName).getJSONObject(j), "pre-operation", pre_ele);
                        }
                        break;
                     case "value":
                        if (tagObj.optJSONArray(tagAttrName) == null) {
                           tag_ele.setAttribute(tagAttrName, tagObj.optString(tagAttrName));
                        } else {
                           this.createChildXML(tagObj.getJSONArray(tagAttrName), "literal-list", "literal", "value", tag_ele);
                        }
                     case "regex-name":
                  }
               } catch (Exception var13) {
                  this.logger.log(Level.WARNING, var13.getMessage());
               }
            }
         }
      } catch (Exception var14) {
         this.logger.log(Level.WARNING, var14.getMessage());
      }
   }

   private void createHttpRequestChild1XML(JSONObject childObj, String tagName, Element parent_ele) {
      try {
         Element child_ele = this.doc.createElement(tagName);
         parent_ele.appendChild(child_ele);

         for (String childObjName : childObj.keySet()) {
            if (childObj.optJSONObject(childObjName) != null) {
               switch (childObjName) {
                  case "file_name":
                     this.createChildXML(childObj.getJSONObject(childObjName), "name", child_ele);
                     break;
                  case "media_type":
                     this.createChildXML(childObj.getJSONObject(childObjName), "media-type", child_ele);
                     break;
                  case "NAME":
                     this.createChildXML(childObj.getJSONObject(childObjName), "name", child_ele);
                     break;
                  case "VALUE":
                     this.createChildXML(childObj.getJSONObject(childObjName), "value", child_ele);
                     break;
                  default:
                     this.createChildXML(childObj.getJSONObject(childObjName), childObjName, child_ele);
               }
            } else if (childObj.optJSONArray(childObjName) != null) {
               byte var10 = -1;
               switch (childObjName.hashCode()) {
                  case 111972721:
                     if (childObjName.equals("value")) {
                        var10 = 0;
                     }
                  default:
                     switch (var10) {
                        case 0:
                           this.createChildXML(childObj.getJSONArray(childObjName), "literal-list", "literal", "value", child_ele);
                     }
               }
            } else if (!childObjName.equals("subnetMatchers") && !childObjName.equals("ipv4ranges")) {
               if (childObjName.equals("operator")) {
                  child_ele.setAttribute(childObjName, StringUtil.toLowerCase(childObj.optString(childObjName)));
               } else {
                  child_ele.setAttribute(childObjName, childObj.get(childObjName).toString());
               }
            }
         }
      } catch (Exception var9) {
         this.logger.log(Level.WARNING, var9.getMessage());
      }
   }

   private void createHttpRequestChild2XML(JSONArray childArr, String tagName, Element parent_ele) {
      try {
         for (int i = 0; i < childArr.length(); i++) {
            JSONObject childObj = childArr.getJSONObject(i);
            this.createHttpRequestChild1XML(childObj, tagName, parent_ele);
         }
      } catch (Exception var6) {
         this.logger.log(Level.WARNING, var6.getMessage());
      }
   }

   private void createHttpRequestXML(JSONArray httpArr, Element parent_ele) {
      try {
         Element httpArr_ele = this.doc.createElement("requests");
         parent_ele.appendChild(httpArr_ele);

         for (int i = 0; i < httpArr.length(); i++) {
            Element tag_ele = this.doc.createElement("request");
            httpArr_ele.appendChild(tag_ele);
            JSONObject tagObj = httpArr.getJSONObject(i);

            for (String tagAttrName : tagObj.keySet()) {
               try {
                  switch (tagAttrName) {
                     case "action":
                     case "name":
                     case "pattern":
                     case "policy":
                     case "operator":
                     case "regex":
                     case "secret":
                     case "type":
                        tag_ele.setAttribute(tagAttrName, tagObj.optString(tagAttrName));
                        break;
                     case "body":
                     case "port":
                     case "querystring":
                     case "remoteip":
                     case "server":
                     case "uri":
                        this.createHttpRequestChild1XML(tagObj.getJSONObject(tagAttrName), tagAttrName, tag_ele);
                        break;
                     case "value":
                        if (tagObj.optJSONObject(tagAttrName) == null) {
                           tag_ele.setAttribute(tagAttrName, tagObj.optString(tagAttrName));
                        } else {
                           this.createHttpRequestChild1XML(tagObj.getJSONObject(tagAttrName), tagAttrName, tag_ele);
                        }
                        break;
                     case "method":
                     case "path":
                        if (tagObj.optJSONObject(tagAttrName) == null) {
                           tag_ele.setAttribute(tagAttrName, tagObj.optString(tagAttrName));
                        } else if (tagObj.optString("action").equals("allow")) {
                           if (tagObj.getJSONObject(tagAttrName).has("value")) {
                              tag_ele.setAttribute(tagAttrName, tagObj.getJSONObject(tagAttrName).optString("value"));
                           }
                        } else {
                           this.createHttpRequestChild1XML(tagObj.getJSONObject(tagAttrName), tagAttrName, tag_ele);
                        }
                        break;
                     case "file":
                     case "param":
                     case "header":
                        this.createHttpRequestChild2XML(tagObj.getJSONArray(tagAttrName), tagAttrName, tag_ele);
                        break;
                     case "response":
                        Element res_ele = this.doc.createElement("response");
                        tag_ele.appendChild(res_ele);
                        JSONArray headerArr = tagObj.getJSONObject(tagAttrName).getJSONArray("header");

                        for (int j = 0; j < headerArr.length(); j++) {
                           this.createChildXML(headerArr.getJSONObject(j), "header", res_ele);
                        }
                     case "regex-name":
                  }
               } catch (Exception var14) {
                  this.logger.log(Level.WARNING, var14.getMessage());
               }
            }
         }
      } catch (Exception var15) {
         this.logger.log(Level.WARNING, var15.getMessage());
      }
   }

   private void createHttpXML() {
      try {
         JSONObject httpObj = this.jsonObj.getJSONObject("POLICIES").getJSONObject("HTTP");

         for (String httpName : httpObj.keySet()) {
            Element http_ele = this.doc.createElement("protocol-http-policy");
            this.policies_ele.appendChild(http_ele);
            http_ele.setAttribute("name", httpName);
            JSONObject httpObjPolicy = httpObj.getJSONObject(httpName);

            for (String httpPolicyName : httpObjPolicy.keySet()) {
               switch (httpPolicyName) {
                  case "CONFIGURATION":
                     this.createConfigXML(httpObjPolicy.getJSONObject(httpPolicyName), http_ele);
                     break;
                  case "POLICIES":
                     this.createPoliciesXML(httpObjPolicy.getJSONObject(httpPolicyName), httpObjPolicy.optJSONObject("POLICIES_REF"), http_ele);
                     break;
                  case "DEFAULT_HEADERS":
                     this.createHttpHeaderXML(httpObjPolicy.getJSONArray(httpPolicyName), http_ele);
                     break;
                  case "REQ_RULES":
                     this.createHttpRequestXML(httpObjPolicy.getJSONArray(httpPolicyName), http_ele);
                     break;
                  case "POLICIES_REF":
                     if (!httpObjPolicy.has("POLICIES")) {
                        this.createPoliciesRefXML(httpObjPolicy.getJSONObject(httpPolicyName), http_ele);
                     }
               }
            }
         }
      } catch (Exception var10) {
         this.logger.log(Level.WARNING, var10.getMessage());
      }
   }

   private void createJSONArrayXML(JSONObject jsonArrayObj, Element parent_ele) {
      try {
         for (String jsonArrayName : jsonArrayObj.keySet()) {
            JSONObject jsonPolicyObj = jsonArrayObj.getJSONObject(jsonArrayName);
            Element jsonArray_ele = this.doc.createElement("jsonarray-policy");
            parent_ele.appendChild(jsonArray_ele);
            jsonArray_ele.setAttribute("name", jsonArrayName);
            if (jsonArrayObj.getJSONObject(jsonArrayName).has("CONFIGURATION")) {
               this.createConfigXML(jsonPolicyObj.getJSONObject("CONFIGURATION"), jsonArray_ele);
            }

            if (jsonPolicyObj.has("RULE")) {
               JSONObject ruleJO = jsonPolicyObj.getJSONObject("RULE");
               if (ruleJO.has("value")) {
                  JSONArray jsonArrayArr = ruleJO.getJSONArray("value");
                  Element jsonArray_value_ele = this.doc.createElement("jsonarray");
                  jsonArray_ele.appendChild(jsonArray_value_ele);

                  for (int i = 0; i < jsonArrayArr.length(); i++) {
                     Element jsonArray_value_item_ele = this.doc.createElement("value");
                     jsonArray_value_ele.appendChild(jsonArray_value_item_ele);
                     JSONObject jsonArrayArrObj = jsonArrayArr.getJSONObject(i);
                     if (jsonArrayArrObj.has("index")) {
                        jsonArray_value_item_ele.setAttribute("index", jsonArrayArrObj.optString("index"));
                     }

                     if (jsonArrayArrObj.has("policy")) {
                        jsonArray_value_item_ele.setAttribute("policy", jsonArrayArrObj.optString("policy"));
                     }

                     if (jsonArrayArrObj.has("range")) {
                        jsonArray_value_item_ele.setAttribute("range", jsonArrayArrObj.optString("range"));
                     }

                     if (jsonArrayArrObj.has("regex")) {
                        jsonArray_value_item_ele.setAttribute("regex", jsonArrayArrObj.optString("regex"));
                     }

                     if (jsonArrayArrObj.has("type")) {
                        jsonArray_value_item_ele.setAttribute("type", jsonArrayArrObj.optString("type"));
                     }

                     if (jsonArrayArrObj.has("value")) {
                        JSONArray temp = jsonArrayArrObj.getJSONArray("value");
                        this.createChildXML(temp, "literal-list", "literal", "value", jsonArray_value_item_ele);
                     }
                  }
               }
            }

            if (jsonPolicyObj.has("POLICIES")) {
               JSONObject policies = jsonPolicyObj.getJSONObject("POLICIES");
               JSONObject referenceObj = null;
               if (jsonPolicyObj.has("POLICIES_REF")) {
                  referenceObj = jsonPolicyObj.getJSONObject("POLICIES_REF");
               }

               this.createPoliciesXML(policies, referenceObj, jsonArray_ele);
            }
         }
      } catch (Exception var14) {
         this.logger.log(Level.WARNING, var14.getMessage());
      }
   }

   private void createJSONObjectDynamicKeyXML(JSONArray keyArr, Element parent_ele) {
      try {
         for (int i = 0; i < keyArr.length(); i++) {
            Element key_ele = this.doc.createElement("key");
            parent_ele.appendChild(key_ele);
            JSONObject dynamicObj = keyArr.getJSONObject(i);

            for (String keyArrName : dynamicObj.keySet()) {
               switch (keyArrName) {
                  case "NAME":
                     Element name_ele = this.doc.createElement("name");
                     key_ele.appendChild(name_ele);
                     if (dynamicObj.getJSONObject(keyArrName).has("regex")) {
                        name_ele.setAttribute("regex", dynamicObj.getJSONObject(keyArrName).optString("regex"));
                     }

                     if (dynamicObj.getJSONObject(keyArrName).has("type")) {
                        name_ele.setAttribute("type", dynamicObj.getJSONObject(keyArrName).optString("type"));
                     }
                     break;
                  case "VALUE":
                     Element value_ele = this.doc.createElement("value");
                     key_ele.appendChild(value_ele);
                     if (dynamicObj.getJSONObject(keyArrName).has("regex")) {
                        value_ele.setAttribute("regex", dynamicObj.getJSONObject(keyArrName).optString("regex"));
                     }

                     if (dynamicObj.getJSONObject(keyArrName).has("type")) {
                        value_ele.setAttribute("type", dynamicObj.getJSONObject(keyArrName).optString("type"));
                     }
               }
            }
         }
      } catch (Exception var12) {
         this.logger.log(Level.WARNING, var12.getMessage());
      }
   }

   private void createJSONObjectKeyXML(JSONArray keyArr, Element parent_ele) {
      try {
         for (int i = 0; i < keyArr.length(); i++) {
            JSONObject keyArrObj = keyArr.getJSONObject(i);
            Element key_ele = this.doc.createElement("key");
            parent_ele.appendChild(key_ele);
            Element regex_list_ele = this.doc.createElement("regexp-list");

            for (String keyArrName : keyArrObj.keySet()) {
               if (keyArrName.equals("policy")) {
                  JSONArray policyArr = keyArrObj.optJSONArray(keyArrName);
                  if (policyArr == null) {
                     key_ele.setAttribute(keyArrName, keyArrObj.optString(keyArrName));
                  } else {
                     for (int j = 0; j < policyArr.length(); j++) {
                        Element regex_ele = this.doc.createElement("regexp");
                        regex_list_ele.appendChild(regex_ele);
                        regex_ele.setAttribute("name", policyArr.optString(j));
                     }
                  }
               } else if (keyArrName.equals("regex-pattern")) {
                  JSONArray regexArr = keyArrObj.getJSONArray(keyArrName);

                  for (int j = 0; j < regexArr.length(); j++) {
                     Element regex_ele = this.doc.createElement("regexp");
                     regex_list_ele.appendChild(regex_ele);
                     regex_ele.setAttribute("value", regexArr.optString(j));
                  }
               } else if (keyArrName.equals("operator")) {
                  key_ele.setAttribute(keyArrName, StringUtil.toLowerCase(keyArrObj.optString(keyArrName)));
               } else {
                  key_ele.setAttribute(keyArrName, keyArrObj.optString(keyArrName));
               }
            }

            if (regex_list_ele.hasChildNodes()) {
               key_ele.appendChild(regex_list_ele);
            }
         }
      } catch (Exception var12) {
         this.logger.log(Level.WARNING, var12.getMessage());
      }
   }

   private void createJSONObjectXML(JSONObject jsonObjObj, Element parent_ele) {
      try {
         for (String jsonObjName : jsonObjObj.keySet()) {
            JSONObject policyObj = jsonObjObj.getJSONObject(jsonObjName);
            Element jsonObj_ele = this.doc.createElement("jsonobject-policy");
            parent_ele.appendChild(jsonObj_ele);
            if (policyObj.has("name")) {
               jsonObj_ele.setAttribute("name", policyObj.optString("name"));
            }

            Element jsonObj_value_ele = this.doc.createElement("jsonobject");
            jsonObj_ele.appendChild(jsonObj_value_ele);

            for (String policyObjName : policyObj.getJSONObject("RULE").keySet()) {
               switch (policyObjName) {
                  case "keys":
                     this.createJSONObjectKeyXML(policyObj.getJSONObject("RULE").getJSONArray("keys"), jsonObj_value_ele);
                     break;
                  case "dynamic-keys":
                     this.createJSONObjectDynamicKeyXML(policyObj.getJSONObject("RULE").getJSONArray("dynamic-keys"), jsonObj_value_ele);
               }
            }

            if (policyObj.has("CONFIGURATION")) {
               this.createConfigXML(policyObj.getJSONObject("CONFIGURATION"), jsonObj_ele);
            }

            if (policyObj.has("POLICIES")) {
               JSONObject referenceObj = null;
               if (policyObj.has("POLICIES_REF")) {
                  referenceObj = policyObj.getJSONObject("POLICIES_REF");
               }

               this.createPoliciesXML(policyObj.getJSONObject("POLICIES"), referenceObj, jsonObj_ele);
            }
         }
      } catch (Exception var12) {
         this.logger.log(Level.WARNING, var12.getMessage());
      }
   }

   private void createPoliciesRefXML(JSONObject referenceObj, Element parent_ele) {
      try {
         if (referenceObj != null) {
            for (String refName : referenceObj.keySet()) {
               JSONArray policyArr = referenceObj.getJSONArray(refName);

               for (int i = 0; i < policyArr.length(); i++) {
                  switch (refName) {
                     case "HTTP":
                        Element policyRef_ele = this.doc.createElement("http");
                        parent_ele.appendChild(policyRef_ele);
                        policyRef_ele.setAttribute("policy", policyArr.optString(i));
                        break;
                     case "CSS":
                        Element policyRef_ele2 = this.doc.createElement("css");
                        parent_ele.appendChild(policyRef_ele2);
                        policyRef_ele2.setAttribute("policy", policyArr.optString(i));
                  }
               }
            }
         }
      } catch (Exception var11) {
         this.logger.log(Level.WARNING, var11.getMessage());
      }
   }

   private void createPoliciesXML(JSONObject policyObj, JSONObject referenceObj, Element parent_ele) {
      try {
         Element policy_ele = this.doc.createElement("policies");
         parent_ele.appendChild(policy_ele);

         for (String policyObjName : policyObj.keySet()) {
            for (String itemName : policyObj.getJSONObject(policyObjName).keySet()) {
               if (this.hasPolicy(referenceObj, policyObjName, itemName)) {
                  switch (policyObjName) {
                     case "HTTP":
                        Element policyRef_ele = this.doc.createElement("http");
                        parent_ele.appendChild(policyRef_ele);
                        policyRef_ele.setAttribute("policy", itemName);
                        break;
                     case "CSS":
                        Element policyRef_ele2 = this.doc.createElement("css");
                        parent_ele.appendChild(policyRef_ele2);
                        policyRef_ele2.setAttribute("policy", itemName);
                  }
               } else {
                  JSONObject singleJsonObj = new JSONObject();
                  singleJsonObj.put(itemName, policyObj.getJSONObject(policyObjName).getJSONObject(itemName));
                  switch (policyObjName) {
                     case "JSONARRAY":
                        this.createJSONArrayXML(singleJsonObj, policy_ele);
                        break;
                     case "JSONOBJECT":
                        this.createJSONObjectXML(singleJsonObj, policy_ele);
                        break;
                     case "ATTRIBUTE":
                        this.createHtmlAttributeDefXML(singleJsonObj, policy_ele);
                        break;
                     case "REGEXP":
                        this.createRegexpXML(singleJsonObj, policy_ele);
                  }
               }
            }
         }
      } catch (Exception var13) {
         this.logger.log(Level.WARNING, var13.getMessage());
      }
   }

   private boolean hasPolicy(JSONObject referenceObj, String parentPolicy, String childPolicy) {
      if (referenceObj == null) {
         return false;
      } else {
         if (referenceObj.has(parentPolicy)) {
            try {
               JSONArray policyArr = referenceObj.getJSONArray(parentPolicy);

               for (int i = 0; i < policyArr.length(); i++) {
                  if (policyArr.optString(i).equals(childPolicy)) {
                     return true;
                  }
               }
            } catch (Exception var6) {
               this.logger.log(Level.WARNING, var6.getMessage());
            }
         }

         return false;
      }
   }

   private void createRegexpXML(JSONObject regexpObj, Element parent_ele) {
      for (String regexpName : regexpObj.keySet()) {
         Element regexp_item_ele = this.doc.createElement("regexp-policy");
         parent_ele.appendChild(regexp_item_ele);

         try {
            if (regexpObj.getJSONObject(regexpName).has("name")) {
               regexp_item_ele.setAttribute("name", regexpObj.getJSONObject(regexpName).optString("name"));
            }

            if (regexpObj.getJSONObject(regexpName).has("value")) {
               regexp_item_ele.setAttribute("value", regexpObj.getJSONObject(regexpName).optString("value"));
            } else {
               regexp_item_ele.setAttribute("value", "");
            }
         } catch (Exception var7) {
            this.logger.log(Level.WARNING, var7.getMessage());
         }
      }
   }

   private void createRootXML() {
      Element waf = this.doc.createElement("waf");
      this.doc.appendChild(waf);
   }

   private String returnXml() {
      try {
         TransformerFactory transformerFactory = TransformerFactory.newInstance("com.sun.org.apache.xalan.internal.xsltc.trax.TransformerFactoryImpl", null);
         Transformer transformer = transformerFactory.newTransformer();
         transformer.setOutputProperty("indent", "yes");
         DOMSource domSource = new DOMSource(this.doc);
         StreamResult streamResult = new StreamResult(new StringWriter());
         transformer.transform(domSource, streamResult);
         return streamResult.getWriter().toString();
      } catch (Exception var5) {
         this.logger.log(Level.WARNING, var5.getMessage());
         return null;
      }
   }

   public String generate() {
      try {
         this.createRootXML();
         if (this.jsonObj.has("CONFIGURATION")) {
            this.createConfigXML(this.jsonObj.getJSONObject("CONFIGURATION"), this.doc.getDocumentElement());
         }

         if (this.jsonObj.has("POLICIES")) {
            this.policies_ele = this.doc.createElement("policies");
            this.doc.getDocumentElement().appendChild(this.policies_ele);
            JSONObject policies = this.jsonObj.getJSONObject("POLICIES");
            if (policies.has("REGEXP")) {
               this.createRegexpXML(policies.getJSONObject("REGEXP"), this.policies_ele);
            }

            if (policies.has("CSS")) {
               this.createCssXml();
            }

            if (policies.has("HTML")) {
               this.createHtmlXML();
            }

            if (policies.has("HTTP")) {
               this.createHttpXML();
            }

            if (policies.has("JSONOBJECT")) {
               this.createJSONObjectXML(policies.getJSONObject("JSONOBJECT"), this.policies_ele);
            }

            if (policies.has("JSONARRAY")) {
               this.createJSONArrayXML(policies.getJSONObject("JSONARRAY"), this.policies_ele);
            }
         }

         return this.returnXml();
      } catch (Exception var2) {
         this.logger.log(Level.WARNING, var2.getMessage());
         return null;
      }
   }
}
