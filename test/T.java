package in.diecast.watch;
import java.util.*; import org.json.*;
public class T {
  static JSONObject st=new JSONObject(); static Set<String> all=new HashSet<String>(Arrays.asList(Core.BRANDS));
  static String run(Set<String> b,String... ids) throws Exception { JSONArray a=new JSONArray();
    for(String s:ids){boolean in=!s.endsWith("-");String id=s.replace("-","");a.put(new JSONObject().put("id",id).put("name",id).put("brand",id.startsWith("m")?"Matchbox":"Hot Wheels").put("inStock",in).put("img",JSONObject.NULL).put("price",179));}
    List<String> o=new ArrayList<String>(); for(JSONObject x:Core.update(st,a,b,1L)) o.add(x.getString("kind")+":"+x.getString("id")); Collections.sort(o); return o.toString(); }
  static void eq(String a,String b){ if(!a.equals(b)) throw new AssertionError(a+" != "+b); }
  public static void main(String[] x) throws Exception {
    Core.use(new JSONObject(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("assets/rules.json")),"UTF-8"))); if(!Core.areaSet("Delivery in 10 minutes Lake Colony, Pune","")||Core.areaSet("Delivery in 8 minutes Select Location","")||!Core.search(0,2).endsWith("matchbox%20car")) throw new AssertionError();
    Set<String> hw=Collections.singleton("Hot Wheels");
    eq(run(hw,"a","b-","m1"),"[]"); eq(run(hw,"a","b"),"[New:b]"); eq(run(all,"a","b","m1"),"[]"); eq(run(all,"a","b","m1","m2"),"[New:m2]");
    eq(run(all,"b","m1","m2"),"[]"); eq(run(all,"a","b","m1","m2"),"[]");
    for(int i=0;i<4;i++) eq(run(all,"b","m1","m2"),"[]"); eq(run(all,"a","b","m1","m2"),"[Back in stock:a]");
    for(int i=0;i<4;i++) eq(run(hw,"a","b"),"[]"); eq(run(all,"a","b","m1","m2"),"[]");
    for(int i=0;i<3;i++) run(all,"a-","b","m1","m2"); eq(run(all,"a","b","m1","m2"),"[Back in stock:a]");
    if(!Core.inArea("Lake Colony, PARK","park, x")||Core.inArea("Delhi","park, ")) throw new AssertionError(); 
    String[][] same={{"Hot Wheels Kei Swap Die Cast Car","Hot Wheels Worldwide Basic Car HW Kei Swap","Hot Wheels Kei Swap Compact Kings Toy Car - For 3+ Years"},{"Hot Wheels HW Test Ride Die Cast Car","Hot Wheels HW Test Ride Model Vehicle | 3+ years | Metal, Plastic","Hot Wheels HW Test Ride Scale Model Toy Car - JJH68, For 3+ Years"},{"Hot Wheels '85 Honda City Turbo II Die Cast Car","Hot Wheels Worldwide Basic Car HW 85 Honda City Turbo II Toy Car for Kids & Collectors"},{"Hot Wheels Duck N' Roll Die Cast Car","Hot Wheels HW Duck N Roll Toy Car | Worldwide Basic Series | For Kids & Collectors | 3+ years"},{"Matchbox Mbx Field Car Convertible Die Cast Car","Matchbox Cars & Vehicles MBX FIELD CAR CONVERTIBLE 1:64 Scale Toy Car for Kids & Collectors"},{"Hot Wheels Tooned Purple Passion Die Cast Car","Hot Wheels Worldwide Basic Car HW Tooned Purple Passion Toy Car for Kids & Collectors"}};
    for(String[] g:same) for(String n:g) eq(Core.key("b",n),Core.key("b",g[0]));
    String[] diff={"Hot Wheels Mod Mill Die Cast Car","Hot Wheels Mid Mill Die Cast Car","Hot Wheels Tooned Volkswagen Golf Mk1 Die Cast Car","Hot Wheels Volkswagen Golf Mk1","Hot Wheels Porsche 911 GT3","Hot Wheels Porsche 911 GT2","Hot Wheels 5-Car Pack","Hot Wheels 2-Car Pack"};
    Set<String> ks=new HashSet<String>(); for(String n:diff) ks.add(Core.key("b",n)); if(ks.size()!=diff.length) throw new AssertionError(ks);
    for(String n:new String[]{"Hot Wheels '85 Honda City Turbo II","Hot Wheels Ford F-150 Lightning Supertruck","Hot Wheels Premium Toy Car | Team Transport","Hot Wheels Nissan Skyline GT-R (R34)"}) if(!Core.good("Hot Wheels",n,"")) throw new AssertionError(n);
    for(String n:new String[]{"Hot Wheels Duck N Roll","Hot Wheels Donut Drifter","Hot Wheels Neon Bone Shaker Monster Truck","Hot Wheels Track Creator Starter Pack"}) if(Core.good("Hot Wheels",n,"")) throw new AssertionError(n);
    if(!Core.good("Hot Wheels","Hot Wheels Bone Shaker","bone shaker, x")||!Core.good("Majorette","Majorette X","")) throw new AssertionError();
    String[][] tidy={{"Hot Wheels","Hot Wheels Worldwide Basic Car | HW Click Shift | Toy Car for Kids & Collectors","Click Shift"},{"Hot Wheels","Hot Wheels HW Test Ride Model Vehicle | 3+ years | Metal, Plastic","Test Ride"},{"Hot Wheels","Hot Wheels Project Twin Mill Scale Model Toy Car - JJH67, For 3+ Years","Project Twin Mill"},{"Hot Wheels","Hot Wheels Kei Swap Compact Kings Toy Car - For 3+ Years","Kei Swap Compact Kings"},{"Matchbox","Matchbox Cars & Vehicles MBX FIELD CAR CONVERTIBLE 1:64 Scale Toy Car for Kids & Collectors","Field Car Convertible"},{"Hot Wheels","Hot Wheels '85 Honda City Turbo II Die Cast Car","'85 Honda City Turbo II"},{"Matchbox","Matchbox 2018 Dodge Durango 164 Scale Die Cast Toy Car with Moving Parts","2018 Dodge Durango with Moving Parts"},{"Hot Wheels","Hot Wheels Mega Hauler With Storage","Mega Hauler With Storage"}};
    for(String[] g:tidy) eq(Core.tidy(g[0],g[1]),g[2]);
    eq(Core.link(0,new JSONObject().put("id","1404237").put("brand","Hot Wheels").put("name","Hot Wheels Kei Swap Die Cast Car")),"https://blinkit.com/prn/hot-wheels-kei-swap-die-cast-car/prid/1404237");
    eq(Core.link(2,new JSONObject().put("id","x").put("brand","Hot Wheels").put("name","Hot Wheels Kei Swap")),"https://www.swiggy.com/instamart/search?custom_back=true&query=Hot+Wheels+Kei+Swap");
    JSONObject z=new JSONObject(); JSONObject a1=new JSONObject().put("a",new JSONObject().put("id","a").put("brand","Hot Wheels").put("name","Hot Wheels Kei Swap Die Cast Car").put("inStock",true).put("price",179).put("since",5L).put("img","")).put("b",new JSONObject().put("id","b").put("brand","Hot Wheels").put("name","Hot Wheels Bone Shaker").put("inStock",false).put("price",9).put("since",9L));
    JSONObject a2=new JSONObject().put("q",new JSONObject().put("id","q").put("brand","Hot Wheels").put("name","Hot Wheels Worldwide Basic Car HW Kei Swap").put("inStock",true).put("price",159).put("since",3L).put("img","x")).put("p",new JSONObject().put("id","p").put("brand","Hot Wheels").put("name","Hot Wheels Porsche 911").put("inStock",true).put("price",JSONObject.NULL).put("since",4L).put("img",""));
    z.put("blinkit",new JSONObject().put("items",a1)).put("bigbasket",new JSONObject().put("items",a2)); boolean[] u={true,true,true,true,true};
    List<JSONObject> L=Core.latest(z,u,false,""); eq(L.size()+" "+L.get(0).optInt("s")+" "+L.get(0).optInt("price")+" "+L.get(0).optLong("since")+L.get(0).optString("img"),"2 3 159 5x"); eq(""+Core.latest(z,u,true,"").size(),"1"); u[3]=false; eq(""+Core.latest(z,u,false,"").size(),"1");
    System.out.println("logic ok"); } }
