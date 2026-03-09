package com.adventnet.rss.parser;

import com.adventnet.rss.core.CategoryIF;
import com.adventnet.rss.core.ChannelBuilderIF;
import com.adventnet.rss.core.ChannelFormat;
import com.adventnet.rss.core.ChannelIF;
import com.adventnet.rss.core.ImageIF;
import com.adventnet.rss.core.ItemEnclosureIF;
import com.adventnet.rss.core.ItemIF;
import com.adventnet.rss.core.ItemSourceIF;
import com.adventnet.rss.core.ParseException;
import com.adventnet.rss.core.TextInputIF;
import com.adventnet.rss.impl.ChannelBuilder;
import com.adventnet.rss.utils.ParserUtils;
import java.net.URL;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jdom.Attribute;
import org.jdom.Element;
import org.jdom.Namespace;

class RSS_2_0_Parser {
   private static Log logger = LogFactory.getLog(
      RSS_2_0_Parser.class$com$adventnet$rss$parser$RSS_2_0_Parser == null
         ? (RSS_2_0_Parser.class$com$adventnet$rss$parser$RSS_2_0_Parser = class$("com.adventnet.rss.parser.RSS_2_0_Parser"))
         : RSS_2_0_Parser.class$com$adventnet$rss$parser$RSS_2_0_Parser
   );
   // $VF: synthetic field
   static Class class$com$adventnet$rss$parser$RSS_2_0_Parser;

   private static CategoryIF getCategoryList(CategoryIF parent, String title, Hashtable children) {
      ChannelBuilder builder = new ChannelBuilder();
      CategoryIF cat = builder.createCategory(parent, title);
      Enumeration itChild = children.keys();

      while (itChild.hasMoreElements()) {
         String childKey = (String)itChild.nextElement();
         getCategoryList(cat, childKey, (Hashtable)children.get(childKey));
      }

      return cat;
   }

   static ChannelIF parse(ChannelBuilderIF cBuilder, Element root) throws ParseException {
      if (cBuilder == null) {
         throw new RuntimeException("Without builder no channel can be created.");
      } else {
         Date dateParsed = new Date();
         logger.debug("start parsing.");
         Namespace defNS = ParserUtils.getDefaultNS(root);
         if (defNS == null) {
            defNS = Namespace.NO_NAMESPACE;
            logger.info("No default namespace found.");
         }

         Namespace dcNS = ParserUtils.getNamespace(root, "dc");
         if (dcNS == null) {
            dcNS = defNS;
         }

         Element channel = root.getChild("channel", defNS);
         if (channel == null) {
            logger.warn("Channel element could not be retrieved from feed.");
            throw new ParseException("No channel element found in feed.");
         } else {
            ChannelIF chnl = cBuilder.createChannel(channel.getChildTextTrim("title", defNS));
            chnl.setFormat(ChannelFormat.RSS_2_0);
            chnl.setDescription(channel.getChildTextTrim("description", defNS));
            chnl.setSite(ParserUtils.getURL(channel.getChildTextTrim("link", defNS)));
            chnl.setLanguage(channel.getChildTextTrim("language", defNS));

            for (Element item : channel.getChildren("item", defNS)) {
               Element elTitle = item.getChild("title", defNS);
               String strTitle = "<No Title>";
               if (elTitle != null) {
                  strTitle = elTitle.getTextTrim();
               }

               if (logger.isDebugEnabled()) {
                  logger.debug("Item element found (" + strTitle + ").");
               }

               Element elLink = item.getChild("link", defNS);
               String strLink = "";
               if (elLink != null) {
                  strLink = elLink.getTextTrim();
               }

               Element elDesc = item.getChild("description", defNS);
               String strDesc = "";
               if (elDesc != null) {
                  strDesc = elDesc.getTextTrim();
               }

               ItemIF rssItem = cBuilder.createItem(chnl, strTitle, strDesc, ParserUtils.getURL(strLink));
               Element elSubject = item.getChild("subject", defNS);
               if (elSubject == null) {
                  elSubject = item.getChild("subject", dcNS);
               }

               if (elSubject != null) {
                  rssItem.setSubject(elSubject.getTextTrim());
               }

               List listCategory = item.getChildren("category", defNS);
               if (listCategory.size() < 1) {
                  listCategory = item.getChildren("category", dcNS);
               }

               if (listCategory.size() > 0) {
                  Hashtable catTable = new Hashtable();
                  Iterator itCat = listCategory.iterator();

                  while (itCat.hasNext()) {
                     Hashtable currTable = catTable;
                     Element elCategory = (Element)itCat.next();
                     String[] titles = elCategory.getTextNormalize().split("/");

                     for (int x = 0; x < titles.length; x++) {
                        if (!currTable.containsKey(titles[x])) {
                           currTable.put(titles[x], new Hashtable());
                        }

                        currTable = (Hashtable)currTable.get(titles[x]);
                     }
                  }

                  ArrayList catList = new ArrayList();
                  Enumeration enumCategories = catTable.keys();

                  while (enumCategories.hasMoreElements()) {
                     String key = (String)enumCategories.nextElement();
                     CategoryIF cat = getCategoryList(null, key, (Hashtable)catTable.get(key));
                     catList.add(cat);
                  }

                  if (catList.size() > 0) {
                     rssItem.setCategories(catList);
                  }
               }

               Element elDate = item.getChild("pubDate", defNS);
               if (elDate == null) {
                  elDate = item.getChild("date", dcNS);
               }

               if (elDate != null) {
                  rssItem.setDate(ParserUtils.getDate(elDate.getTextTrim()));
               }

               rssItem.setFound(dateParsed);
               Element elAuthor = item.getChild("author", defNS);
               if (elAuthor == null) {
                  elAuthor = item.getChild("creator", dcNS);
               }

               if (elAuthor != null) {
                  rssItem.setCreator(elAuthor.getTextTrim());
               }

               Element elComments = item.getChild("comments", defNS);
               String strComments = "";
               if (elComments != null) {
                  strComments = elComments.getTextTrim();
               }

               rssItem.setComments(ParserUtils.getURL(strComments));
               Element elGuid = item.getChild("guid", defNS);
               if (elGuid != null) {
                  String guidUrl = elGuid.getTextTrim();
                  if (guidUrl != null) {
                     boolean permaLink = true;
                     Attribute permaLinkAttribute = elGuid.getAttribute("isPermaLink", defNS);
                     if (permaLinkAttribute != null) {
                        String permaLinkStr = permaLinkAttribute.getValue();
                        if (permaLinkStr != null) {
                           permaLink = Boolean.valueOf(permaLinkStr);
                        }
                     }

                     rssItem.setGuid(guidUrl);
                     rssItem.setPermaLink(permaLink);
                  }
               }

               Element elSource = item.getChild("source", defNS);
               if (elSource != null) {
                  String sourceName = elSource.getTextTrim();
                  Attribute sourceAttribute = elSource.getAttribute("url", defNS);
                  if (sourceAttribute != null) {
                     String sourceLocation = sourceAttribute.getValue().trim();
                     ItemSourceIF itemSource = cBuilder.createItemSource(rssItem, sourceName, sourceLocation, null);
                     rssItem.setSource(itemSource);
                  }
               }

               Element elEnclosure = item.getChild("enclosure", defNS);
               if (elEnclosure != null) {
                  URL location = null;
                  String type = null;
                  int length = -1;
                  Attribute urlAttribute = elEnclosure.getAttribute("url", defNS);
                  if (urlAttribute != null) {
                     location = ParserUtils.getURL(urlAttribute.getValue().trim());
                  }

                  Attribute typeAttribute = elEnclosure.getAttribute("type", defNS);
                  if (typeAttribute != null) {
                     type = typeAttribute.getValue().trim();
                  }

                  Attribute lengthAttribute = elEnclosure.getAttribute("length", defNS);
                  if (lengthAttribute != null) {
                     try {
                        length = Integer.parseInt(lengthAttribute.getValue().trim());
                     } catch (NumberFormatException var36) {
                        logger.warn(var36);
                     }
                  }

                  ItemEnclosureIF itemEnclosure = cBuilder.createItemEnclosure(rssItem, location, type, length);
                  rssItem.setEnclosure(itemEnclosure);
               }
            }

            Element image = channel.getChild("image", defNS);
            if (image != null) {
               ImageIF rssImage = cBuilder.createImage(
                  image.getChildTextTrim("title", defNS),
                  ParserUtils.getURL(image.getChildTextTrim("url", defNS)),
                  ParserUtils.getURL(image.getChildTextTrim("link", defNS))
               );
               Element imgWidth = image.getChild("width", defNS);
               if (imgWidth != null) {
                  try {
                     rssImage.setWidth(Integer.parseInt(imgWidth.getTextTrim()));
                  } catch (NumberFormatException var35) {
                     logger.warn("Error parsing width: " + var35.getMessage());
                  }
               }

               Element imgHeight = image.getChild("height", defNS);
               if (imgHeight != null) {
                  try {
                     rssImage.setHeight(Integer.parseInt(imgHeight.getTextTrim()));
                  } catch (NumberFormatException var34) {
                     logger.warn("Error parsing height: " + var34.getMessage());
                  }
               }

               Element imgDescr = image.getChild("description", defNS);
               if (imgDescr != null) {
                  rssImage.setDescription(imgDescr.getTextTrim());
               }

               chnl.setImage(rssImage);
            }

            Element txtinp = channel.getChild("textinput", defNS);
            if (txtinp != null) {
               TextInputIF rssTextInput = cBuilder.createTextInput(
                  txtinp.getChildTextTrim("title", defNS),
                  txtinp.getChildTextTrim("description", defNS),
                  txtinp.getChildTextTrim("name", defNS),
                  ParserUtils.getURL(txtinp.getChildTextTrim("link", defNS))
               );
               chnl.setTextInput(rssTextInput);
            }

            Element copyright = channel.getChild("copyright", defNS);
            if (copyright != null) {
               chnl.setCopyright(copyright.getTextTrim());
            }

            Element rating = channel.getChild("rating", defNS);
            if (rating != null) {
               chnl.setRating(rating.getTextTrim());
            }

            Element docs = channel.getChild("docs", defNS);
            if (docs != null) {
               chnl.setDocs(docs.getTextTrim());
            }

            Element generator = channel.getChild("generator", defNS);
            if (generator != null) {
               chnl.setGenerator(generator.getTextTrim());
            }

            Element ttl = channel.getChild("ttl", defNS);
            if (ttl != null) {
               chnl.setTtl(Integer.parseInt(ttl.getTextTrim()));
            }

            Element pubDate = channel.getChild("pubDate", defNS);
            if (pubDate != null) {
               chnl.setPubDate(ParserUtils.getDate(pubDate.getTextTrim()));
            }

            Element lastBuildDate = channel.getChild("lastBuildDate", defNS);
            if (lastBuildDate != null) {
               chnl.setLastBuildDate(ParserUtils.getDate(lastBuildDate.getTextTrim()));
            }

            List listCategoryx = channel.getChildren("category", defNS);
            if (listCategoryx.size() < 1) {
               listCategoryx = channel.getChildren("category", dcNS);
            }

            if (listCategoryx.size() > 0) {
               Hashtable catTable = new Hashtable();
               Iterator itCat = listCategoryx.iterator();

               while (itCat.hasNext()) {
                  Hashtable currTable = catTable;
                  Element elCategory = (Element)itCat.next();
                  String[] titles = elCategory.getTextNormalize().split("/");

                  for (int x = 0; x < titles.length; x++) {
                     if (!currTable.containsKey(titles[x])) {
                        currTable.put(titles[x], new Hashtable());
                     }

                     currTable = (Hashtable)currTable.get(titles[x]);
                  }
               }

               ArrayList catList = new ArrayList();
               Enumeration enumCategories = catTable.keys();

               while (enumCategories.hasMoreElements()) {
                  String key = (String)enumCategories.nextElement();
                  CategoryIF cat = getCategoryList(null, key, (Hashtable)catTable.get(key));
                  catList.add(cat);
               }

               if (catList.size() > 0) {
                  chnl.setCategories(catList);
               }
            }

            Element managingEditor = channel.getChild("managingEditor", defNS);
            if (managingEditor != null) {
               chnl.setCreator(managingEditor.getTextTrim());
            }

            Element webMaster = channel.getChild("webMaster", defNS);
            if (webMaster != null) {
               chnl.setPublisher(webMaster.getTextTrim());
            }

            Element cloud = channel.getChild("cloud", defNS);
            if (cloud != null) {
               String _port = cloud.getAttributeValue("port", defNS);
               int port = -1;
               if (_port != null) {
                  try {
                     port = Integer.parseInt(_port);
                  } catch (NumberFormatException var33) {
                     logger.warn(var33);
                  }
               }

               chnl.setCloud(
                  cBuilder.createCloud(
                     cloud.getAttributeValue("domain", defNS),
                     port,
                     cloud.getAttributeValue("path", defNS),
                     cloud.getAttributeValue("registerProcedure", defNS),
                     cloud.getAttributeValue("protocol", defNS)
                  )
               );
            }

            chnl.setLastUpdated(dateParsed);
            return chnl;
         }
      }
   }

   // $VF: synthetic method
   static Class class$(String x0) {
      try {
         return Class.forName(x0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
