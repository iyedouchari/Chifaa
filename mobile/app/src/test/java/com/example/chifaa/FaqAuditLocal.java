package com.example.chifaa;
import org.json.*;
import java.util.*;
import java.nio.file.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class FaqAuditLocal {
 @Test public void all() throws Exception {
  JSONObject all=new JSONObject(new String(Files.readAllBytes(Paths.get("build/faq-audit/sample.json")),"UTF-8"));
  List<JSONObject> sheets=new ArrayList<>();
  JSONArray lib=all.getJSONArray("items");
  for(int i=0;i<lib.length();i++) sheets.add(lib.getJSONObject(i));
  JSONObject qs=all.getJSONObject("questions");
  assertEquals(41,qs.length());
  List<String> out=new ArrayList<>();
  for (Iterator<String> it=qs.keys();it.hasNext();) {
   String k=it.next(),q=qs.getString(k);
   JSONObject m=all.getJSONObject("answers").getJSONObject(k);
   CompanionReply reply=CompanionReply.resolve(q,m,CompanionReply.needsLibrary(q,m)?sheets:Collections.emptyList());
   String dest=reply.destination.name();
   if(!reply.contentId.isEmpty()){
    assertFalse(reply.reference.trim().isEmpty());
    for(JSONObject row:sheets) if(row.getString("content_id").equals(reply.contentId)) {
     dest=row.getString("topic");
     assertEquals("French",row.getString("language"));
     assertTrue(reply.demo||reply.text.contains("sans validation"));
    }
   }
   if(dest.equals("DIRECTORY")) dest+=":"+CompanionReply.serviceCategory(q);
   if(dest.equals("NONE"))dest=reply.text.substring(0,Math.min(reply.text.length(),14));
   out.add(k+" "+dest);
  }
  Collections.sort(out);
  Files.write(Paths.get("build/faq-audit/result.txt"),out);
 }
}
