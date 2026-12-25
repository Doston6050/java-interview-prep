package uz.javaprep.tts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Pronouncer {

    public static final String VERSION = "p1";

    public record Segment(String lang, String text, String uz, boolean joined) {
    }

    private static final char CODE_START = '\u0001';
    private static final char CODE_END = '\u0002';
    private static final Pattern TOKEN = Pattern.compile("\\S+");
    private static final Pattern APOSTROPHE_SUFFIX = Pattern.compile("^([A-Za-z][A-Za-z0-9_.()-]*?)['ʼ’‘`]([a-zA-Zʻʼ'’‘]+)$");
    private static final Pattern ACRONYM = Pattern.compile("^[A-Z][A-Z0-9]{1,5}s?$");
    private static final Pattern IDENTIFIER = Pattern.compile(".*([a-z][A-Z]|[A-Z][a-z]+[A-Z]|[A-Za-z]_[A-Za-z]|[A-Za-z]\\.[A-Za-z]|[A-Za-z]\\(\\)).*");
    private static final Pattern ENGLISH_LETTERS = Pattern.compile(".*(w|th|ph|ck|gh|ee|ou|c(?!h)).*|.*[^aeiouy]y|.*[bcdfgklmnprstvz]e");
    private static final Set<String> UZBEK_LIKE = Set.of("kafe", "kofe", "tire", "kupe", "atelye", "pyure");
    private static final Pattern LATIN_WORD = Pattern.compile("[A-Za-z][A-Za-z0-9_.()-]*");
    private static final Set<String> WORD_ACRONYMS = Set.of("JSON", "REST", "CRUD", "SOLID", "JAR", "AJAX", "YAML", "NULL");
    private static final Map<String, String> SYMBOLS = Map.ofEntries(
            Map.entry("==", "qo'sh teng"),
            Map.entry("!=", "teng emas"),
            Map.entry("->", "strelka"),
            Map.entry("→", ""),
            Map.entry("&&", "va"),
            Map.entry("||", "yoki"),
            Map.entry("+=", "plyus teng"),
            Map.entry("++", "plyus plyus"),
            Map.entry("--", "minus minus"),
            Map.entry("::", "ikki nuqta"),
            Map.entry("=", "teng"));
    private static final Map<Character, String> LETTERS = new HashMap<>();
    private static final Map<String, String> RESPELL = new HashMap<>();

    static {
        String[] letters = {"ey", "bi", "si", "di", "i", "ef", "ji", "eych", "ay", "jey", "key", "el", "em", "en", "ou", "pi", "kyu", "ar", "es", "ti", "yu", "vi", "dablyu", "eks", "vay", "zed"};
        for (int i = 0; i < letters.length; i++) {
            LETTERS.put((char) ('A' + i), letters[i]);
        }
        String words = """
                object=objekt objects=objekts class=klass classes=klasses method=metod methods=metods field=fild fields=filds
                abstraction=ebstrekshn abstract=ebstrekt encapsulation=enkepsyuleyshn inheritance=inheritens
                polymorphism=polimorfizm interface=interfeys interfaces=interfeysis implementation=implementeyshn
                implements=implements extends=ikstends override=overrayd overriding=overrayding overloading=overlouding
                constructor=konstrakter instance=instans reference=referens state=steyt behavior=bihevyor
                association=assoushieyshn aggregation=egrigeyshn composition=kompozishn coupling=kapling cohesion=kouhijn
                loose=lus tight=tayt low=lou high=hay pillars=pillarz pillar=pillar blueprint=bluprint
                public=pablik private=prayvit protected=protektid static=stetik final=faynal void=voyd return=ritern
                new=nyu this=zis super=super null=nal true=tru false=fols default=difolt package=pekij import=import
                string=string integer=intejer int=int long=long double=dabl float=flout boolean=bulin char=char byte=bayt
                short=short var=var record=rekord enum=inam sealed=sild permits=permits switch=svich case=keys
                break=breyk continue=kontinyu while=vayl for=for if=if else=els try=tray catch=kech finally=faynali
                throw=srou throws=srouz exception=iksepshn exceptions=iksepshns error=error checked=chekt unchecked=anchekt
                runtime=rantaym compile=kompayl compiler=kompayler time=taym bytecode=baytkoud source=sors code=koud
                heap=hip stack=stek metaspace=metaspeys memory=memori garbage=garbij collector=kolekter thread=tred
                threads=treds synchronized=sinkronayzd volatile=volatayl lock=lok executor=igzekyuter future=fyucher
                stream=strim streams=strims lambda=lamda optional=opshnal function=fankshn functional=fankshnal
                predicate=predikat consumer=konsyumer supplier=saplayer collection=kolekshn collections=kolekshns
                list=list set=set map=mep queue=kyu deque=dek tree=tri hash=hesh key=ki value=velyu entry=entri
                array=errey arraylist=erreylist linkedlist=linkdlist hashmap=heshmep hashset=heshset treemap=trimep
                iterator=itereyter iterable=itarebl comparable=komparabl comparator=kompareyter generic=jenerik generics=jeneriks
                wrapper=reper autoboxing=autoboksing unboxing=anboksing equals=ikvalz hashcode=heshkoud tostring=tustring
                getter=geter setter=seter get=get getname=getneym setname=setneym builder=bilder factory=fektori singleton=singlton
                pattern=pettern design=dizayn spring=spring boot=but bean=bin beans=binz context=kontekst container=konteyner
                controller=kontroller service=servis repository=ripozitori component=kompounent configuration=konfigureyshn
                dependency=dipendensi injection=injekshn autowired=autoayrd application=eplikeyshn properties=propertiz
                request=rikvest response=rispons session=seshn filter=filter servlet=servlet security=sikyuriti token=touken
                hibernate=haybernet entity=entiti transaction=tranzekshn transactional=tranzekshnal query=kveri database=deytabeys
                table=teybl column=kolam index=indeks join=joyn select=silekt insert=insert update=apdeyt delete=dilit
                docker=doker maven=meyven gradle=greydl java=java framework=freymvork library=laybreri
                client=klayent server=server cache=kesh caching=keshing event=ivent listener=lisner message=mesij
                test=test testing=testing mock=mok unit=yunit integration=integreyshn endpoint=endpoynt controllers=kontrollers
                interview=intervyu developer=divelloper backend=bekend frontend=frontend web=veb flux=flaks reactive=riyektiv
                publisher=pablisher subscriber=sabskrayber backpressure=bekpresher immutable=immyutabl mutable=myutabl
                procedural=prosijural declarative=diklarativ imperative=imperativ paradigm=paradaym programming=prougreming
                dog=dog cat=ket animal=enimal sound=saund eat=it car=kar engine=enjin team=tim player=pleyer account=akaunt
                balance=belens deposit=dipozit withdraw=uizdrou shape=sheyp circle=serkl payment=peymant checkout=chekaut
                accelerate=akseleyreyt speed=spid color=kalor calculator=kalkyuleyter printer=printer print=print println=printlayn
                json=jeyson rest=rest crud=krad solid=solid jar=jar ajax=ejeks yaml=yeml
                lifecycle=layfsaykl whole=houl write=rayt read=rid file=fayl files=fayls find=faynd name=neym same=seym
                take=teyk safe=seyf side=sayd date=deyt age=eyj range=reynj line=layn lines=layns item=aytem items=aytems
                data=deyta all=ol any=eni by=bay my=may fly=flay to=tu of=ov no=nou none=nan first=ferst old=ould random=rendom
                match=mech matches=mechiz flat=flet sorted=sortid core=kor cloud=klaud dynamic=daynemik postgresql=postgres-kyu-el
                template=templeyt generate=jenereyt iterate=itereyt describe=diskrayb compare=kompeyr reduce=ridyus average=everij
                destroy=distroy manager=menejer provider=provayder resolver=rizolver view=vyu wild=vayld wire=vayr undertow=andertou
                unique=yunik shallow=shellou gateway=geytvey include=inklud exclude=iksklud ignore=ignor store=stor
                pool=pul loop=lup root=rut tool=tul tools=tulz book=buk boot=but
                concurrent=konkarent linked=linkd oriented=orientid signature=signecher user=yuzer users=yuzers order=order
                orders=orders variable=veriabl cannot=kennot math=mes max=meks type=tayp types=tayps value=velyu
                system=sistem out=aut main=meyn args=args length=lenks size=sayz add=ed remove=rimuv contains=konteynz
                finalize=faynalayz finalized=faynalayzd finalizer=faynalayzer finalizing=faynalayzing finalization=faynalayzeyshn
                applications=eplikeyshnz
                """;
        for (String pair : words.trim().split("\\s+")) {
            int eq = pair.indexOf('=');
            RESPELL.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
    }

    private Pronouncer() {
    }

    public static List<Segment> segments(String raw) {
        String text = prepare(raw);
        List<Segment> result = new ArrayList<>();
        StringBuilder uz = new StringBuilder();
        StringBuilder en = new StringBuilder();
        StringBuilder enUz = new StringBuilder();
        boolean joined = false;
        Matcher m = TOKEN.matcher(text);
        int last = 0;
        boolean inCode = false;
        while (m.find()) {
            String gap = text.substring(last, m.start());
            last = m.end();
            String token = m.group();
            boolean forced = inCode || token.indexOf(CODE_START) >= 0;
            if (token.indexOf(CODE_END) >= 0) {
                inCode = false;
            } else if (token.indexOf(CODE_START) >= 0) {
                inCode = true;
            }
            int end = token.indexOf(CODE_END);
            if (end >= 0 && end + 1 < token.length() && Character.isLetter(token.charAt(end + 1))) {
                token = token.substring(0, end) + "'" + token.substring(end + 1);
            }
            token = token.replace(String.valueOf(CODE_START), "").replace(String.valueOf(CODE_END), "");
            if (token.isEmpty()) {
                continue;
            }
            Word w = word(token, forced);
            if (w.english() == null) {
                if (!en.isEmpty()) {
                    flushEn(result, en, enUz);
                    appendGap(uz, gap.contains("\n") ? "\n" : " ");
                } else {
                    appendGap(uz, gap);
                }
                uz.append(w.lead()).append(w.uzbek()).append(w.trail());
            } else {
                if (!uz.isEmpty()) {
                    result.add(new Segment("uz", uz.toString().strip(), uz.toString().strip(), joined));
                    joined = false;
                    uz.setLength(0);
                } else if (!en.isEmpty()) {
                    en.append(' ');
                    enUz.append(' ');
                }
                en.append(w.lead()).append(english(w.english())).append(w.suffix().isEmpty() ? w.trail() : "");
                enUz.append(w.lead()).append(respell(w.english())).append(w.suffix().isEmpty() ? w.trail() : "");
                if (!w.suffix().isEmpty()) {
                    flushEn(result, en, enUz);
                    uz.append(w.suffix()).append(w.trail());
                    joined = true;
                }
            }
        }
        flushEn(result, en, enUz);
        if (!uz.toString().isBlank()) {
            result.add(new Segment("uz", uz.toString().strip(), uz.toString().strip(), joined));
        }
        return result;
    }

    public static String uzbekText(String raw) {
        StringBuilder sb = new StringBuilder();
        for (Segment s : segments(raw)) {
            if (s.uz().isBlank()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(s.joined() ? "" : " ");
            }
            sb.append(s.uz());
        }
        return sb.toString().replaceAll("[ \\t]+", " ").strip();
    }

    static String english(String token) {
        String t = token.replace("()", "").replaceAll("(?<=[A-Za-z0-9])[._-](?=[A-Za-z])", " ");
        t = t.replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ").replaceAll("(?<=[A-Z])(?=[A-Z][a-z])", " ");
        StringBuilder sb = new StringBuilder();
        for (String part : t.split(" ")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(isLetterAcronym(part) ? String.join(" ", part.replaceAll("s$", "").split("")) : part);
        }
        return sb.toString();
    }

    static String respell(String token) {
        String t = token.replace("()", "").replaceAll("(?<=[A-Za-z0-9])[._-](?=[A-Za-z])", " ");
        String whole = RESPELL.get(t.toLowerCase(Locale.ROOT).replace(" ", ""));
        if (whole != null && !isLetterAcronym(t)) {
            return whole;
        }
        t = t.replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ").replaceAll("(?<=[A-Z])(?=[A-Z][a-z])", " ");
        StringBuilder sb = new StringBuilder();
        for (String part : t.split(" ")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            if (isLetterAcronym(part)) {
                StringBuilder letters = new StringBuilder();
                for (char c : part.replaceAll("s$", "").toCharArray()) {
                    String name = Character.isDigit(c) ? String.valueOf(c) : LETTERS.get(c);
                    if (name != null) {
                        letters.append(letters.isEmpty() ? "" : "-").append(name);
                    }
                }
                sb.append(letters);
            } else {
                String known = known(part.toLowerCase(Locale.ROOT));
                if (known == null && part.length() == 1 && Character.isLetter(part.charAt(0))) {
                    known = LETTERS.get(Character.toUpperCase(part.charAt(0)));
                }
                sb.append(known != null ? known : rules(part.toLowerCase(Locale.ROOT)));
            }
        }
        return sb.toString();
    }

    private static String known(String lower) {
        String whole = RESPELL.get(lower);
        if (whole != null || lower.length() < 4 || !lower.endsWith("s")) {
            return whole;
        }
        String base = RESPELL.get(lower.substring(0, lower.length() - 1));
        if (base == null) {
            return null;
        }
        return base + (base.matches(".*[ptkfsh]$") ? "s" : "z");
    }

    static String rules(String w) {
        String s = w.replace("tion", "shn").replace("sion", "shn").replace("ture", "cher").replace("ph", "f")
                .replace("th", "t").replace("ck", "k").replace("ee", "i").replace("ea", "i").replace("oo", "u")
                .replace("qu", "kv").replace("igh", "ay").replace("wr", "r").replace("w", "v").replace("x", "ks");
        s = s.replaceAll("c(?=[eiy])", "s").replaceAll("c(?!h)", "k");
        if (s.length() > 3 && s.endsWith("y")) {
            s = s.substring(0, s.length() - 1) + "i";
        }
        if (s.length() > 4 && s.endsWith("ed")) {
            s = s.substring(0, s.length() - 2) + "d";
        }
        if (s.length() > 4 && s.matches(".*[^aeiou]e$")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    record Word(String lead, String english, String suffix, String uzbek, String trail) {
    }

    static Word word(String token, boolean forced) {
        int a = 0;
        while (a < token.length() && "(\"«“'@".indexOf(token.charAt(a)) >= 0) {
            a++;
        }
        int b = token.length();
        while (b > a && ".,;:!?\"»”'".indexOf(token.charAt(b - 1)) >= 0) {
            b--;
        }
        if (b > a && token.charAt(b - 1) == ')' && !token.substring(a, b).endsWith("()")) {
            b--;
            while (b > a && ".,;:!?".indexOf(token.charAt(b - 1)) >= 0) {
                b--;
            }
        }
        String lead = token.substring(0, a);
        String core = token.substring(a, b);
        String trail = token.substring(b);
        if (SYMBOLS.containsKey(core)) {
            return new Word(lead, null, "", SYMBOLS.get(core), trail);
        }
        Matcher suffix = APOSTROPHE_SUFFIX.matcher(core);
        if (suffix.matches() && suffix.group(1).replace("()", "").length() >= 3 && isEnglish(suffix.group(1), forced)) {
            return new Word(lead, suffix.group(1), suffix.group(2).toLowerCase(Locale.ROOT), null, trail);
        }
        if (isEnglish(core, forced)) {
            return new Word(lead, core, "", null, trail);
        }
        return new Word(lead, null, "", core, trail);
    }

    static boolean isEnglish(String core, boolean forced) {
        if (!LATIN_WORD.matcher(core).matches() || core.chars().noneMatch(Character::isLetter)) {
            return false;
        }
        if (forced) {
            return true;
        }
        if (core.contains("-")) {
            for (String part : core.split("-")) {
                if (!part.isEmpty() && !isEnglish(part, false)) {
                    return false;
                }
            }
            return true;
        }
        String lower = core.toLowerCase(Locale.ROOT);
        return ACRONYM.matcher(core).matches()
                || IDENTIFIER.matcher(core).matches()
                || RESPELL.containsKey(lower)
                || (lower.endsWith("s") && RESPELL.containsKey(lower.substring(0, lower.length() - 1)))
                || (ENGLISH_LETTERS.matcher(lower).matches() && !UZBEK_LIKE.contains(lower));
    }

    private static boolean isLetterAcronym(String part) {
        return ACRONYM.matcher(part).matches() && !WORD_ACRONYMS.contains(part.replaceAll("s$", ""));
    }

    private static void flushEn(List<Segment> result, StringBuilder en, StringBuilder enUz) {
        if (!en.toString().isBlank()) {
            result.add(new Segment("en", en.toString().strip(), enUz.toString().strip(), false));
        }
        en.setLength(0);
        enUz.setLength(0);
    }

    private static void appendGap(StringBuilder sb, String gap) {
        if (!sb.isEmpty()) {
            sb.append(gap.contains("\n") ? "\n" : " ");
        }
    }

    private static String prepare(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.replaceAll("(?s)```.*?```", " ")
                .replaceAll("`([^`\\n]+)`", CODE_START + "$1" + CODE_END);
        return SpeechTextPreparer.clean(text);
    }
}
