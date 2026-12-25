package com.novaxr;
import android.content.Context;
import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.Cursor;
import android.provider.Settings;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
final class LicenseClient {
    private static final String[] HASHES = {
        "d1dc15cc16bc545c9ac93e267d63db0dbffd5bbc953041fd29908c599e35b528",
        "788ddf38f55226e9655c0551b1159fac357fd1948f6e1b7bc7507d6000d5b846",
        "74bbdb6808835b645a0d2603cb788a6f3ad29297fd253991b9a11790828d2c8d",
        "caeb2c8bfbce0613779566aab7d4caa9fc92a29ebf882e5b6388386b6b886f25",
        "06f62c0600eef2a66bb4da3eaffe9ec9ce80ddc6058177019789dec1a06ae59d",
        "7532268f7266b0efad5f47bedc4e713961148d6bcd434d6108a5dc88a4fe0c33",
        "2acf216bcd4ce21dfd24fc6e50b7a20ab60fb4602e624e1728310a921c5af0d2",
        "481a53c5985537aa77b6279144b3fa37a73872329cf1533bc958a888fb4f3109",
        "0e385edee67a742797f6822085420d08eead2875b8a5413a42ecf62957b4d4a7",
        "5dbc8db8d4089d50b481997dbce3a2524aacdae7e6ba03f435bbcf6e962aac7b",
        "05105f8d2f419df36970e103ea6875414d94839279a1cf80af745977c82f432f",
        "0abf8132e2748d5434608acfd12fe98debcad58f0984ff6d696b3d345442ab30",
        "7a19a8ede3b09009617e0466936a1f77b23f41b18da43b3d4ca5af771e4d87f0",
        "3da2864c10ab963e1977406641b6f4b3817091cbd601c5f7410f450cacc50a36",
        "8c003a2e5b172f75715420a272ea31709e24e43cae72a8b8385f01292e77908b",
        "ff16de4cf70c30daf82ee6aa078c5da2152eed9a76fdd3ae86e3f82716984d69",
        "3baf8638c5db33776a5b3bca614c58eb1fd82fb2fb78d4678e77101c20f117be",
        "eb95139f3f018ab3e054fc3d7863f0e7e2cbef7dd1563e23ce56c0e33bb0deec",
        "397b2ea509c16c8ea51806ac63c6c802e318f8c41da601c5db22952785033e09",
        "9e7fca5ddf271870c10fd4f1b3ab4dcae74bac90d981a5a43da6df9d545e8c08",
        "068472645f75c07667807d4375c403f4f54dbff76b6c1a0e1a5b52c594754a8a",
        "b8fabfccce3dc44dfda7b9151cb210833b6c354e93d85f72a31bddd11c9a0245",
        "93491decd9aba9cabbaeb395251994bf06b994317e966502c4a7211fbfd78802",
        "33ac2095aa363b6c298d805b8fb2a3d6a246a88ebbd00367b23a395ae07ef7f1",
        "07145ff5ee6f823e03a27c2a65af20b3a26d3de5adab032a4eb8ed503fd4166e",
        "4f13584a7d689fe17f5ce22eedadedd03b665a476b6a448a5543057854fdc82c",
        "005e9636bfc80f462c39d243d7cf127b001f9263e66cbf5ba747fa3358893eb5",
        "ebd8db858032eca74a9bb3f1ded42fd03ee66423d733e450aeb42ed93cc4d6de",
        "1049d1de39dcd660f140eeab05fb61fba3c7d680df51b1650fed078512430a7e",
        "a98b259e1bbc64fce5a362df9bee75f26b9aaadde62a6ea5f2a4b495f51c7b29",
        "0d4315015bc220eda17a69050ac2c6ee661e6ad7279d5ea3aa98f1caa607a1a1",
        "c5016b81f710dae7f4aef86ff6a2cc5bfd152e0fbd3df3c78180eae2e132fa02",
        "476ade061cd097be0e80fbe496f4c3e80f86f394eb6c297fff48fc10415d4029",
        "3189aa645c0b78461882d4ea6c0f9d1d280fedaa2b99a4b7686adf4c9f385022",
        "fb9e683afb309124d4c47ecf12eff29ec79da35919e7cbb1e3c8ab975d3b3780",
        "cbe817f14754cbcc0ab4e347a4eb4cbef4fc08def712601f8fd77a25970e48a2",
        "3303309fcd5077eea7b784e6422bfe4b16112842c26014681fdd13cc6d0c2584",
        "2249bf74b4e56d81d16e051776b080ab2f8209ddb0d4a05a504baffb0e1a5591",
        "e461707e294fa0576c9ae010ea56fa3cb28d49af32a6aa02e4a6df0d18f92bf4",
        "6e0321912c1293f84a417ed751d8a5d666b58efd1d0a93eae7d41d5dbb84c21d",
        "557e1591238fe442153252dafb3fa72be93cce2190fd47f63f1e181aac4303c5",
        "f098dc28cbc56b1ddb40c220f1e4bacae5ff64ea0ff533400254d5b9f45de265",
        "9265c9f978e9984b091c536d6bafc91f52f4e0b4d7630fb33b2b7ae1fb9d3fdf",
        "c1d4136237d32ad6ce6648b536f455488bdc1ee8c81f5c1b09e82386ff91eb7e",
        "a8ec346f5cec6eba5e21c6f941777ea656186347f7a5a0594c2eedf7f862d840",
        "82f8f6f92483c3d77d0ae25e818ad7c57b0e2da746d86ac054adae7daecda3a9",
        "d16062abcafb328e4aa06a2568447ef8b1402b14423549f42f8c523d09143f39",
        "d876a9e95b3efcb45ab99fd82bdc055d539e2edb2619e73839839626f720dc16",
        "1433aad47e4114d6cffcf33e9425ba071653a4229cac2d53c4d826501e7870d0",
        "57cb80d7d7940598c32554e04d74aab5cc9faae4eac33f2614e9fd8436f0eaf2",
        "ae23f4671bebb7fe274d540edcb9978225d4cb256a7f9382fe094dee517ba35e",
        "e9854487e9798f3f293615e6314f3639f6919a539e5c78a2bb9b7ce2f3f14a2b",
        "2653c64a3ff0a2ea55532c523640010b8b397cc58681a86c11167c74a4762104",
        "335ef18e043819b49a24d3afb4726553efa85f09e1fbdf7ed7fe1a4afac5647f",
        "2ebe38750997cb0551b37c8ad2995c4262bd4e9295f71de5d4598fd555a9ac9e",
        "117c4934cf47dfeee2a4731551e0bbd423db89769e6476707e1d2498a4a34b4e",
        "ff3f565e1cd9b7e54e1bd0b6048eb2a4afff7e0211c91f845b67612a2c355883",
        "6a33ebc0b11757742781f32fb504d9cf362600328933b4fd3face208335b23d7",
        "0735aad9b41ec4d14e370ce56ba8046976a2c3fb99951ed07694e217aa8832a3",
        "a60373b29bb81de3b9c1de71619d0beaea0e7d1ac7ea8aff58e5d1f4b1bed325",
        "fb73612b5d43e29872e9f128e7ba648336d1b606543141d51aa4ec909dddbda6",
        "4aee28029dfe3f295009be667ca13a3a52f24054af11763c530e525a9036c46e",
        "6e42779f83b85421b3c20889298d6f8ab0a52a6e9f7c6533bdb999c5b5fd8605",
        "d0659efc6196c6a655fb85ff53f06d728b5bee57e065a0058b30e205de817c74",
        "b0df043e1861931842bf12c4b6121392cdfc60b5bf56fdb0aaabd1970e13416c",
        "4d6ab021a64ef028b7e0c4aaa1dcfd36335bb5d08c1ab926a8782de59cb3dfb5",
        "abc346dcbd085ad11d3064f3091d9d74ce5420ac12d15c5d7387e46653f50647",
        "36482c7715541ee114ad77caf8225dc22628067fb7e7941f104384cf0dc6dcd6",
        "5b6f26fe87ce5ca90ad25ec9fbdd36645b9ee2e60965557d15179b32dd21b5b8",
        "9c73e0a9002db5dbaa99ad0a4edfaced626307fe280d820c7693fdc97ecd08d9",
        "f5b9335f8765c813656d179b66824ee798fd681815df140fc3bc4f4b59eb7845",
        "6367fbcaa82bb44b406b24338f261754496fbdec6eb92cc954539ebdb2b5cb12",
        "0dbd4f59b7a6b0623c302cc1dd707adb470c4e60051f9ee4ab7ae50187f26e54",
        "7e5394e654f5a4860df3bb957da28307794e769b2afbe51ae84d2bdf35fe6719",
        "0020a36ca0e3d140b8b35d4c37889ec290d52c185adc9fae72224454cc9257b2",
        "aefcf38f8d51074eb5089fd44f92b870dec20d29280af22beee263bebc6374be",
        "77e20c30118852ce3a0c6900947ce52be044f467d691cd26abd3cd871446c253",
        "ec3e0332d9587f652886d00bffa6973867513d0c3ce0eca7f0c1f4499729a205",
        "416d560a71db97fe0d6120a3517827b0ebc936b2c203cd50bdd1febb5d27185c",
        "997d4921fda71b1bb1b31cb802dc8c1f079c1157428dbc5bf43a44f2e8591009",
        "d0867932e7aa7fe496f79216367c728841841ed0d29d642397f7bbaf7446b339",
        "359b28232efc463933c20611f0b1fa3ebe5c40a750fe23aca593cc967fb86fad",
        "10adcf59c207806f35fb593ab363ca9a8cf78703989d6b867d75e0a2a340d068",
        "e40c724814b89d6512c230e537251d6094282c2309554a5bb7cc602f8245c582",
        "59b744c574befeebd5530701e57b1fb15bf3d4882415ab724a7ebd8db9a4cfca",
        "e4ac5983ad696192c13ef9f1173e92062df9c54b4506f3ca8d22a5b83154108c",
        "8723f27ef9bf3d1760e258ed00848e60508793117a09d6b20b0750e937bb6ab4",
        "92f3ea367a67dc3d02927f1e712e675bdf2070d2394abe9b7359235d3cc37318",
        "aa79842b1ebe230d1e2683ff4ae85a839628db682eeb147712d0b38067d09fcd",
        "527ee8979f814b2f1bfa4c3b480a1a7b58100cf68ffebf6cf88677d3c7a91124",
        "d49e0a7738adec02b985d2b7e77abd22b9777029b2608fb1ef8e110217f99d35",
        "43ba79791dec307d8258813066b6679961bc311002c73869ab914c66f324e11d",
        "f7aa5a66195cae7732ac118ba27d52b12ee14c8bfe838b37f383b8c4c5c93d6a",
        "9e692838973990c8e98dd5c10ba3e909aadd3d7e30f32ffe3b5aac44fbd3c401",
        "d9af5ba44ce2999f5f28d94ecee935ebfb904995fbc4e858876b6c1130926f17",
        "d799ee88905f0ec87e31ea29f57e186b227312500d3587d89ec4d121782258ab",
        "52ef32ca3fb82d3c5b9ae58753680e6a6aac3a5534de72660d6b5ca723e0dcff",
        "07f079237f3e7cc5ce03843f65b9706a5a7cc827afe71a33a5ac4f987c96a564",
        "360439c7e1b0d32a595530262a0366bff69fde780d7236343d5636c75ad1b474",
        "2e36e9d8e1bb4f62cf36eb243dcf02de60663054cde22aed9681c940e2d46885"
    };
    private static String hash(String s) throws Exception {
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder out=new StringBuilder(); for(byte b:bytes) out.append(String.format(Locale.ROOT,"%02x",b & 255)); return out.toString();
    }
    private static final class Store extends SQLiteOpenHelper {
        Store(Context c){super(c,"mobilefy_licenses.db",null,1);}
        public void onCreate(SQLiteDatabase db){
            db.execSQL("CREATE TABLE licenses (key_hash TEXT PRIMARY KEY, device_hash TEXT)");
            for(String h:HASHES){ContentValues v=new ContentValues();v.put("key_hash",h);db.insertOrThrow("licenses",null,v);}
        }
        public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){}
    }
    static synchronized String verify(Context ctx,String key){
        try {
            String id=Settings.Secure.getString(ctx.getContentResolver(),Settings.Secure.ANDROID_ID);
            if(id==null || id.isEmpty()) return "Identificador indisponível";
            String device=hash("mobilefy-v1:"+id), k=hash(key.trim().toUpperCase(Locale.ROOT));
            try(Store store=new Store(ctx)){
                SQLiteDatabase db=store.getWritableDatabase(); db.beginTransaction();
                try {
                    String bound;
                    try(Cursor c=db.query("licenses",new String[]{"device_hash"},"key_hash=?",new String[]{k},null,null,null)){
                        if(!c.moveToFirst()) return "KEY inválida"; bound=c.getString(0);
                    }
                    if(bound!=null && !bound.equals(device)) return "KEY vinculada a outro aparelho neste banco local";
                    if(bound==null){ContentValues v=new ContentValues();v.put("device_hash",device);db.update("licenses",v,"key_hash=?",new String[]{k});}
                    db.setTransactionSuccessful(); return null;
                } finally {db.endTransaction();}
            }
        } catch(Exception e){return "Não foi possível validar a licença local";}
    }
}
