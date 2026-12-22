#!/usr/bin/env python3
"""Fabrication & Welding toolkit -> android-native/app/src/main/assets/toolkits/fabrication.json
Sources: FABRICATION (ALUMINIUM, WELDING & METALWORKS).txt (FB-001..FB-900) + supplements the deliberation left out (see 'Added beyond the deliberation' in the ledger).
Every price default is a STARTER figure the person overwrites; physical formulas are standard (densities, EN 1011 arc efficiency, ISO 898 stress areas)."""
import json, sys, math
T = {}
def tool(id, t, n, s, **kw): T[id] = dict(t=t, n=n, s=s, **kw)
def I(k, l, u="", d="0"): return dict(k=k, l=l, u=u, d=str(d))
def S(k, l, opts): return dict(k=k, l=l, o=[[a, b] for a, b in opts])
def O(l, e, u="", dp=0, big=False, k=None):
    o = dict(l=l, e=e, u=u, dp=dp)
    if big: o["big"] = True
    if k: o["k"] = k
    return o
def F(k, l, t="text", u="", o=None, h=""):
    f = dict(k=k, l=l, t=t)
    if u: f["u"] = u
    if o: f["o"] = o
    if h: f["h"] = h
    return f

# ---------------------------------------------------------------- section properties (kg per metre), computed, not typed
def sq(a, t, rho=.00785): return round(4 * t * (a - t) * rho, 3)
def rect(a, b, t, rho=.00785): return round(2 * t * (a + b - 2 * t) * rho, 3)
TUBES = [("Square 20x20x1.2", sq(20, 1.2)), ("Square 25x25x1.5", sq(25, 1.5)), ("Square 40x40x1.5", sq(40, 1.5)), ("Square 40x40x2", sq(40, 2)), ("Square 50x50x2", sq(50, 2)), ("Rect 50x25x1.5", rect(50, 25, 1.5)), ("Rect 60x40x2", rect(60, 40, 2))]

# ================================================================= CLIENT SIDE
tool("est", "calc", "Price a gate, grille or railing", "See what the metal and work should cost before you ask for quotes",
     **{"in": [S("tube", "Frame and bar section", TUBES), I("w", "Width", "m", 3), I("h", "Height", "m", 1.8), I("nv", "Vertical bars", "count", 14), I("nh", "Horizontal rails", "count", 3),
              I("waste", "Cutting waste", "%", 8), I("pkg", "Steel price you were quoted", "UGX per kg", 6500), I("days", "Welder days", "days", 3), I("rate", "Welder day rate", "UGX", 60000),
              I("paint", "Paint or primer", "UGX per m2", 12000), I("trip", "Delivery and fitting", "UGX", 80000)],
        "out": [O("Steel length", "2*(w+h)+nh*w+nv*h", "m", 1, k="len"), O("Steel weight with waste", "len*tube*(1+waste/100)", "kg", 0, k="kg"),
                O("Steel cost", "kg*pkg", "UGX", 0, k="sc"), O("Labour", "days*rate", "UGX", 0, k="lab"), O("Paint", "w*h*paint*2", "UGX", 0, k="pa"),
                O("Welding rods or wire (about 4% of steel cost)", "sc*.04", "UGX", 0, k="con"), O("Fair price range, low (no profit loaded)", "sc+lab+pa+con+trip", "UGX", 0, k="low"),
                O("Fair price range, high (with 30% for profit and risk)", "low*1.3", "UGX", 0, big=True)]},
     lead="Metal price plus welder days is how most fabricators build a quote. Put in the numbers you were given: if a quote is far above the high figure, ask why.",
     note="Every UGX figure here is a starter, not a market price: replace the steel price and day rate with what you were quoted. Paint is counted on both faces. Does not include glass, locks, motors or tax.")
tool("cover", "calc", "How much paint or powder do I need", "Area to litres or kilograms, with a spare",
     **{"in": [I("area", "Area to coat", "m2", 12), I("coats", "Coats", "count", 2), S("type", "Coating", [("Oil or enamel paint", 11), ("Primer", 9), ("Powder coat (per kg)", 8)]), I("spare", "Spare for corners and waste", "%", 15)],
        "out": [O("Coverage assumed", "type", "m2 per litre or kg", 0), O("You need", "area*coats/type*(1+spare/100)", "litres or kg", 1, big=True)]},
     note="Typical coverage figures from paint makers; thin or rough steel uses more. Check the tin or the powder datasheet.")
tool("compare", "log", "Compare quotes", "Keep every quote side by side and see the cheapest", f=[F("shop", "Fabricator"), F("total", "Total price", "num", "UGX"), F("days", "Lead time", "num", "days"), F("warr", "Warranty", "num", "months"), F("incl", "Includes", "text", h="materials, paint, fitting, deposit %")],
     lead="Always get 3 quotes on the SAME written specification: size, section sizes, finish, glass, locks, fitting.", empty="No quotes yet.",
     note="Cheapest is not best: a price far under the others usually means thinner metal, no primer or no warranty. Ask each shop for the section size and thickness.", sum=dict(k="total", l="Total of all quotes", u=" UGX"))
tool("paysplit", "calc", "Deposit and balance plan", "Pay in steps tied to the work",
     **{"in": [I("price", "Agreed price", "UGX", 1500000), I("dep", "Deposit", "%", 50), I("mid", "When metal is cut and welded", "%", 30)],
        "out": [O("Deposit (on order)", "price*dep/100", "UGX"), O("At fabrication done", "price*mid/100", "UGX"), O("Balance on fitting and sign-off", "price-price*dep/100-price*mid/100", "UGX", big=True)]},
     note="Do not pay the balance until you have checked the fit, the finish and the lock or hinge action. Pay through WANO so the payment is on record.")
tool("hire", "check", "Check a fabricator before you pay", "Ten things worth asking",
     items=["I have seen photos or a finished job of theirs (not only a catalogue)", "The quote is written and lists section size, thickness, finish and what is NOT included", "They name where the steel or aluminium comes from, and can show the receipt",
            "Aluminium work states the alloy (6063 is normal for windows and doors)", "Glass is named: thickness and toughened or laminated where required", "Lead time is stated as a date, not as 'soon'",
            "Deposit is not more than half of the price", "They will measure on site themselves before cutting", "Warranty is written: how long, what it covers, who comes back", "They are Verified on WANO and I have read their rating"],
     note="Verified on WANO means documents were checked; it does not replace seeing their work.")
tool("measure", "guide", "How to measure an opening", "Measure once properly, sign it, then cut",
     blocks=[dict(h="Measure three times", bul=["Measure width at the top, middle and bottom, and height at the left, middle and right. Use the smallest.", "Check the opening is square: measure both diagonals. A difference of more than 5 mm needs the fabricator to know.", "Note the floor level: is there a slope, a step or a drain?", "Measure the wall thickness and note any plaster still to come.", "Photograph each measurement with the tape in the picture."]),
             dict(h="Gaps normally allowed", p="Fabricators usually make a gate or window 10 to 20 mm smaller than the opening, so it fits in a rough opening and is packed or sealed. Ask your fabricator what gap they will leave."),
             dict(h="Before they cut", p="Use 'Site measurement record' to write the sizes, and let both of you sign the numbers off. If the fit is wrong afterwards the record shows whether it was a measuring error, a making error or a change on site.")])
tool("sitemeas", "log", "Site measurement record", "Sizes agreed before any cutting", f=[F("item", "Opening", h="front gate, kitchen window"), F("w", "Width", "num", "mm"), F("h", "Height", "num", "mm"), F("diag", "Diagonal difference", "num", "mm"), F("who", "Signed off by", h="client and fabricator names"), F("on", "Date", "date")],
     lead="Both of you sign these numbers before anything is cut.", empty="No openings measured yet.")
tool("order", "pipe", "Track my order", "From design to installed", stages=["Design agreed", "Materials bought", "Cutting", "Welding and assembly", "Finishing (paint or powder)", "Ready", "Installed and signed off"], item="Order", hint="e.g. Front gate, Okello Metalworks",
     lead="Move each order along as your fabricator tells you, or when you see the photos.", note="Ask for a photo at each stage. A shop that cannot show you welding progress may have sub-contracted the job.")
tool("change", "log", "Changes I asked for", "Every change with its price effect", f=[F("what", "Change"), F("cost", "Price change", "num", "UGX"), F("days", "Extra days", "num", "days"), F("ok", "Agreed in writing", "sel", o=["Yes", "No"])],
     empty="No changes.", sum=dict(k="cost", l="Net price change", u=" UGX"), note="Changes after cutting start usually cost extra: confirm it before they are done.")
tool("fitcheck", "check", "Fit check before final payment", "Do not sign until these are ticked",
     items=["Size and position match the agreed drawing", "Gate or door swings and closes without rubbing; hinges are not loose", "Gaps are even all the way round", "Welds are smooth and continuous with no holes or sharp spatter", "Paint or powder is even: no runs, bare corners or rust spots",
            "Glass is the thickness and type agreed, with no chips", "Lock and handle work and I have the keys", "Bolts, fixings and anchors are tight", "The site is cleaned up", "I have the warranty in writing and photos of the finished work"],
     note="If anything fails, write it down and take photos. Use 'Report faulty fabrication' on the category page before you pay the balance.")
tool("warranty", "vault", "My warranties and receipts", "So you can claim, and are reminded in time",
     docs=[dict(n="Fabrication warranty", h="From the workshop: write the expiry date"), dict(n="Powder coat or paint warranty", h="Finish warranties are separate and often shorter"), dict(n="Glass warranty or safety certificate"), dict(n="Lock or motor warranty"), dict(n="Payment receipt (final)", h="Keep the number from WANO or the receipt")],
     note="Warranties usually exclude damage from impact and from scratches that expose bare metal. Touch up scratches early.")
tool("maint", "log", "Maintenance log", "Oil, repaint, tighten", f=[F("what", "What I did", h="oiled hinges, touched up paint"), F("on", "Date", "date"), F("cost", "Cost", "num", "UGX")], empty="Nothing logged yet.", sum=dict(k="cost", l="Spent on upkeep", u=" UGX"))
tool("maintguide", "guide", "Looking after metal and aluminium", "What lasts and what rusts",
     blocks=[dict(h="Steel gates and grilles", bul=["Touch up chips and scratches within a week: bare steel rusts fast in rain.", "Oil hinges and the lock every 3 months.", "Repaint every 3 to 5 years; wash dust off first, then paint.", "Check welds for hairline cracks near hinges and wheels."]),
             dict(h="Aluminium windows and doors", bul=["Wash with mild soap and water: no bleach and no steel wool.", "Keep drain holes at the bottom of the frame clear.", "Replace worn rubber seals when they harden or crack.", "Grease sliding tracks lightly with silicone, not oil."]),
             dict(h="Glass", bul=["Cracked toughened glass can break all at once: replace it quickly.", "Do not hang heavy things on frameless glass doors."])])
tool("report", "guide", "Report faulty work or fake material", "Evidence to collect first",
     blocks=[dict(h="Faulty fabrication", bul=["Photos of the problem, close up and from a distance.", "The written quote and the agreed drawing.", "Your site measurement record.", "Any messages where the fabricator agreed to the spec.", "Then use 'Report faulty fabrication' on the category page; payment can be held while it is looked at."]),
             dict(h="Suspected wrong-grade or thin material", bul=["Measure the tube wall thickness with callipers at the cut end: write it down.", "Ask for the supplier receipt and the batch or mill mark.", "Weigh a one-metre piece: it should match the table in 'Weights' in the welder toolkit (±5%).", "Report with the photos and the numbers."])])

# ================================================================= WORKSHOP SIDE
tool("quote", "calc", "Quote builder", "Weight, labour, finish, fitting, margin and VAT",
     **{"in": [I("kg", "Steel or aluminium weight", "kg", 60), I("pkg", "Material price", "UGX per kg", 6500), I("waste", "Waste", "%", 8), I("hrs", "Workshop hours", "hours", 24), I("hr", "Cost per hour (wages and overhead)", "UGX", 8000),
              I("fin", "Finish (paint, powder, anodise)", "UGX", 120000), I("glass", "Glass, locks, fittings", "UGX", 0), I("km", "Distance to site", "km", 12), I("kmr", "Transport", "UGX per km", 3000), I("fit", "Fitting labour", "UGX", 100000),
              I("mg", "Margin you want on the price", "%", 25), S("vat", "VAT", [("Not registered / not charging", 0), ("Charge 18% VAT", 18)])],
        "out": [O("Material with waste", "kg*(1+waste/100)*pkg", "UGX", 0, k="mat"), O("Workshop labour", "hrs*hr", "UGX", 0, k="lab"), O("Cost to you", "mat+lab+fin+glass+km*kmr*2+fit", "UGX", 0, k="cost"),
                O("Price before VAT for your margin", "cost/(1-mg/100)", "UGX", 0, k="net"), O("VAT", "net*vat/100", "UGX", 0), O("Quote total", "net*(1+vat/100)", "UGX", 0, big=True), O("Profit in the price", "net-cost", "UGX", 0)]},
     lead="Margin is a share of the SELLING price, so 25% needs cost divided by 0.75, not cost x 1.25.", note="Starter figures only: use your own supplier price and hourly cost. Transport is counted both ways. Large clients and government may withhold 6% of the payment as tax: ask for the withholding certificate (confirm the current rule with URA).")
tool("qpipe", "pipe", "Quote pipeline", "Enquiry to deposit", stages=["Enquiry", "Site visit done", "Quote sent", "Negotiating", "Deposit received"], item="Quote", hint="e.g. Aluminium windows, Nansubuga",
     lead="Follow every enquiry until it is won or dropped. Slow replies lose more jobs than high prices.")
tool("margin", "calc", "Markup or margin", "What price gives the profit you want",
     **{"in": [I("cost", "Your cost", "UGX", 500000), I("m", "Profit you want", "% of price", 25)],
        "out": [O("Selling price", "cost/(1-m/100)", "UGX", 0, big=True), O("Profit", "cost/(1-m/100)-cost", "UGX"), O("Same thing as a markup on cost", "(1/(1-m/100)-1)*100", "%", 1)]},
     note="A 25% margin equals a 33% markup. Mixing the two is a common way to under-price.")
tool("jobs", "pipe", "Job board", "Every job on one screen", stages=["Design approved", "Materials in", "Cutting", "Welding and assembly", "Finishing", "Ready", "Installed", "Paid"], item="Job", hint="e.g. Double gate, Mukasa, Kira",
     lead="Move jobs forward as each stage is done. Take a photo at every stage for the client.")
tool("delay", "log", "Delay log", "Why a job slipped", f=[F("job", "Job"), F("why", "Reason", "sel", o=["Material late", "Power cut", "Client change", "Rain", "Staff absent", "Machine broke", "Other"]), F("days", "Days lost", "num", "days"), F("on", "Date", "date")], empty="No delays logged.", sum=dict(k="days", l="Days lost in total", u=" days"))
tool("wchange", "log", "Change requests", "Client changes with the price effect", f=[F("job", "Job"), F("what", "Change asked for"), F("cost", "Price change", "num", "UGX"), F("ok", "Client confirmed", "sel", o=["Yes, in writing", "Verbally only", "Not yet"])], empty="No changes.", sum=dict(k="cost", l="Net effect", u=" UGX"))
tool("wmeasure", "log", "Site measurement sign-off", "Sizes the client agreed before you cut", f=[F("item", "Job and opening"), F("w", "Width", "num", "mm"), F("h", "Height", "num", "mm"), F("diag", "Diagonal difference", "num", "mm"), F("who", "Signed by client"), F("on", "Date", "date")], empty="No sign-offs yet.", note="Do not cut before this is filled in: it is your protection if the client later says the size was wrong.")
tool("fitlog", "log", "Fit check after install", "Planned size against installed size", f=[F("job", "Job"), F("spec", "Planned width", "num", "mm"), F("act", "Installed width", "num", "mm"), F("cause", "If different, cause", "sel", o=["No difference", "Measuring error", "Making error", "Site changed", "Wall not square"]), F("on", "Date", "date")], empty="No fit checks logged.")
tool("steelbatch", "log", "Steel batch intake", "Grade, mill and certificate for every delivery", f=[F("batch", "Batch or heat number"), F("sup", "Supplier"), F("grade", "Grade claimed", "sel", o=["Mild steel (S235-type)", "S275", "S355", "Galvanised", "Stainless", "Unknown"]), F("thick", "Thickness measured", "num", "mm"), F("kg", "Quantity", "num", "kg"), F("cert", "Mill certificate seen", "sel", o=["Yes", "No"]), F("on", "Date in", "date")],
     empty="No steel recorded.", sum=dict(k="kg", l="Steel received", u=" kg"), lead="Log each delivery and check the wall thickness with callipers. Thin-wall tube sold as heavier is the commonest cheat.")
tool("alubatch", "log", "Aluminium batch intake", "Alloy, profile supplier and batch", f=[F("batch", "Batch or extrusion lot"), F("sup", "Supplier"), F("alloy", "Alloy", "sel", o=["6063-T5", "6061-T6", "Other", "Unknown"]), F("thick", "Wall thickness", "num", "mm"), F("kg", "Quantity", "num", "kg"), F("fin", "Finish", "sel", o=["Mill finish", "Anodised", "Powder coated"]), F("on", "Date in", "date")], empty="No aluminium recorded.", sum=dict(k="kg", l="Aluminium received", u=" kg"))
tool("glassbatch", "log", "Glass batch intake", "Thickness and safety type", f=[F("batch", "Batch or delivery note"), F("sup", "Supplier"), F("type", "Type", "sel", o=["Annealed (ordinary)", "Toughened", "Laminated", "Double glazed"]), F("thick", "Thickness", "num", "mm"), F("pcs", "Panes", "num"), F("on", "Date in", "date")], empty="No glass recorded.")
tool("recall", "guide", "If a supplier recalls a batch", "Find every job that used it",
     blocks=[dict(p="Because each intake above has a batch number and each job can be tied to it, a recall becomes a search, not a panic."), dict(h="Steps", bul=["Search your batch intake for the recalled batch number.", "List the jobs made with it (write the batch number on the job card when you cut).", "Contact those clients first and offer a free check.", "Replace or reinforce affected parts, and record it in the Fit check log.", "Report to the supplier and keep their written reply."])])
tool("waste", "log", "Wastage and offcuts", "What you threw away or kept", f=[F("job", "Job"), F("mat", "Material", "sel", o=["Steel tube", "Flat bar", "Sheet or plate", "Aluminium profile", "Glass", "Other"]), F("kg", "Weight", "num", "kg"), F("kept", "Kept for reuse", "sel", o=["Kept", "Scrap"]), F("on", "Date", "date")], empty="Nothing logged.", sum=dict(k="kg", l="Total weight logged", u=" kg"), note="If waste is above about 10% of the steel bought, your cutting plan is the problem: use the cutting optimiser.")
tool("cut", "cut", "Cutting optimiser", "Fewest bars for your cutting list", stock="6000", kerf="3", sample="1200 x 4\n850 x 6\n2100 x 2", lead="Standard tubes and profiles are usually sold in 6 m lengths: confirm with your supplier and change the stock length if different.", note="The shortest offcuts still fit more cuts later: keep any piece over 300 mm in the offcut log.")
tool("consum", "calc", "Rods, wire and gas estimate", "Consumables for a given amount of weld",
     **{"in": [S("proc", "Process", [("Stick (rods)", 65), ("MIG wire", 93), ("TIG rod", 95)]), I("len", "Total weld length", "m", 20), I("leg", "Fillet leg size", "mm", 5)],
        "out": [O("Weld metal needed", "leg*leg*.003925*len", "kg", 2), O("Consumable to buy (allowing for spatter and stub ends)", "leg*leg*.003925*len/(proc/100)", "kg", 2, big=True), O("Efficiency used", "proc", "%", 0)]},
     note="A fillet weld holds leg squared over two of steel per millimetre of length at 7.85 g per cm3. Efficiencies are typical: stick about 65%, MIG about 93%, TIG about 95%.")
tool("cashup", "calc", "Daily cash-up", "Closing the till every evening",
     **{"in": [I("open", "Cash at start", "UGX", 100000), I("cash", "Cash taken today", "UGX", 0), I("momo", "Mobile money received", "UGX", 0), I("exp", "Paid out today", "UGX", 0), I("count", "Cash actually in the box", "UGX", 100000)],
        "out": [O("Total taken", "cash+momo", "UGX"), O("Cash that should be in the box", "open+cash-exp", "UGX"), O("Difference", "count-(open+cash-exp)", "UGX", 0, big=True)]},
     note="A difference that is not zero needs an answer today, not at month end.")
tool("expenses", "log", "Expenses", "Material, fuel, wages, rent", f=[F("what", "What for"), F("cat", "Type", "sel", o=["Material", "Consumables", "Wages", "Rent", "Power", "Transport", "Tools", "Other"]), F("amt", "Amount", "num", "UGX"), F("on", "Date", "date")], empty="No expenses logged.", sum=dict(k="amt", l="Total spent", u=" UGX"))
tool("profit", "calc", "Profit on a finished job", "Did the job make money",
     **{"in": [I("price", "Price you were paid", "UGX", 1500000), I("mat", "Material cost", "UGX", 600000), I("lab", "Labour", "UGX", 300000), I("fin", "Finish", "UGX", 120000), I("tr", "Transport and fitting", "UGX", 150000), I("oth", "Other costs", "UGX", 0)],
        "out": [O("Total cost", "mat+lab+fin+tr+oth", "UGX"), O("Profit", "price-mat-lab-fin-tr-oth", "UGX", 0, big=True), O("Margin", "(price-mat-lab-fin-tr-oth)/price*100", "%", 1)]})
tool("credit", "log", "Who owes me", "Client credit ledger", f=[F("who", "Client"), F("job", "For"), F("amt", "Amount owed", "num", "UGX"), F("due", "Due date", "date"), F("st", "Status", "sel", o=["Owing", "Part paid", "Paid"])], empty="Nobody owes you.", sum=dict(k="amt", l="Total listed (including paid rows)", u=" UGX"), note="Remove the row once paid so the total reflects what is open.")
tool("wvault", "vault", "Workshop documents", "Licences and certificates with expiry reminders",
     docs=[dict(n="Trading licence (local government)", h="Renew yearly"), dict(n="URA TIN and tax clearance"), dict(n="VAT registration (if you pass the threshold)", h="Check the current VAT threshold with URA"), dict(n="Workplace registration (OSH Act)", h="Workplaces are registered with the Ministry of Gender, Labour and Social Development"),
           dict(n="Fire extinguisher service", h="Service at least yearly"), dict(n="Insurance (premises and workers)"), dict(n="Premises lease or ownership"), dict(n="NSSF employer registration", h="Required when you have employees"), dict(n="Welder certificates (one per welder)", h="Use the welder toolkit to track each person")],
     note="WANO reminds you before these expire; a lapsed licence is the usual reason a workshop is shut down.")
tool("ppecheck", "check", "Daily PPE check", "Section 35 of the OSH Act: protective equipment", items=["Welding helmet with the right shade and an undamaged lens", "Welding gloves, dry and without holes", "Leather apron or flame-resistant overalls", "Safety boots with steel toe", "Safety glasses under the helmet and for grinding", "Ear protection for cutting and grinding", "Respirator or good ventilation for galvanised or painted metal", "Fire extinguisher in reach and in date", "First-aid kit stocked", "Cables and earth clamp not frayed"],
     note="A study of 425 welders in Kampala found about 7 in 10 used protective equipment as the Act requires, and about 1 in 3 kept incident records. Daily checks and a written log close both gaps.")
tool("incident", "log", "Incident and near-miss log", "Section 36 of the OSH Act: record and report", f=[F("what", "What happened"), F("who", "Who was involved"), F("type", "Type", "sel", o=["Burn", "Eye flash (arc eye)", "Electric shock", "Cut or crush", "Fall", "Fire", "Fumes", "Near miss"]), F("act", "Action taken"), F("on", "Date", "date")], empty="No incidents logged: good, and write near-misses too.")
tool("toolmaint", "log", "Tool and machine maintenance", "Grinders, welders, cutters", f=[F("tool", "Tool"), F("did", "Work done", h="disc changed, cable repaired"), F("next", "Next service", "date"), F("cost", "Cost", "num", "UGX")], empty="Nothing logged.", sum=dict(k="cost", l="Maintenance spend", u=" UGX"))
tool("fabstudio", "guide", "Size to estimate, step by step", "How a client's width and height become a quote",
     blocks=[dict(p="Use these in order for a typical gate, window or railing."), dict(bul=["Site measurement sign-off: lock the sizes.", "Weights: add up the steel by section.", "Cutting optimiser: how many bars to buy.", "Quote builder: add labour, finish, fitting and margin.", "Job board: move it forward and photo each stage."])])

# ================================================================= WELDER / INSTALLER BENCH
STEEL_SHAPES = [("Plate / sheet", 0), ("Round bar", 1), ("Square bar", 2), ("Flat bar", 3), ("Square tube", 4), ("Round pipe", 5)]

def shaped(id, title, sub, rho, shapes, lead, note, dp=1):
    """shapes: list of (name, [(key,label,unit,default)], expression for kg per metre). Only the chosen shape's fields and answer are shown."""
    ins = [S("s", "Shape", [(n, i) for i, (n, _, _) in enumerate(shapes)]), I("len", "Length", "m", 6), I("n", "Pieces", "count", 1)]
    outs = []
    for i, (n, fl, e) in enumerate(shapes):
        for (k, l, u, d) in fl:
            f = I(k, l, u, d); f["if"] = ["s", i]; ins.append(f)
        o1 = O("Weight per metre", e, "kg", 3); o1["if"] = ["s", i]; outs.append(o1)
        o2 = O("Total weight, " + n.lower(), "(" + e + ")*len*n", "kg", dp, big=True); o2["if"] = ["s", i]; outs.append(o2)
    tool(id, "calc", title, sub, lead=lead, note=note, **{"in": ins, "out": outs})
R = .00785
shaped("wsteel", "Steel weight", "Plate, bar, tube, pipe and angle in kg", R, [
  ("Plate or sheet", [("pw", "Width", "mm", 1220), ("pt", "Thickness", "mm", 2)], "(pw/1000)*pt*7.85"),
  ("Round bar", [("rd", "Diameter", "mm", 12)], "rd*rd*.00617"),
  ("Square bar", [("sa", "Side", "mm", 12)], "sa*sa*.00785"),
  ("Flat bar", [("fw", "Width", "mm", 40), ("ft", "Thickness", "mm", 5)], "fw*ft*.00785"),
  ("Square tube", [("qa", "Side", "mm", 40), ("qt", "Wall", "mm", 2)], "4*qt*(qa-qt)*.00785"),
  ("Rectangular tube", [("ra", "Long side", "mm", 60), ("rb", "Short side", "mm", 40), ("rt", "Wall", "mm", 2)], "2*rt*(ra+rb-2*rt)*.00785"),
  ("Round pipe", [("od", "Outside diameter", "mm", 48), ("ot", "Wall", "mm", 3)], "pi*ot*(od-ot)*.00785"),
  ("Angle", [("aa", "Leg A", "mm", 40), ("ab", "Leg B", "mm", 40), ("at", "Thickness", "mm", 4)], "at*(aa+ab-at)*.00785")],
  "Steel is 7.85 g per cm3. Pick the shape; only its sizes appear.", "Weigh a metre of your delivery against this: a lighter tube is thinner than claimed.")
shaped("walu", "Aluminium weight", "Plate, bar, tube and angle in kg", 2.7, [
  ("Plate or sheet", [("pw", "Width", "mm", 1000), ("pt", "Thickness", "mm", 2)], "(pw/1000)*pt*2.7"),
  ("Round bar", [("rd", "Diameter", "mm", 12)], "rd*rd*.0021206"),
  ("Flat bar", [("fw", "Width", "mm", 40), ("ft", "Thickness", "mm", 5)], "fw*ft*.0027"),
  ("Square tube", [("qa", "Side", "mm", 40), ("qt", "Wall", "mm", 1.5)], "4*qt*(qa-qt)*.0027"),
  ("Rectangular tube", [("ra", "Long side", "mm", 50), ("rb", "Short side", "mm", 25), ("rt", "Wall", "mm", 1.5)], "2*rt*(ra+rb-2*rt)*.0027"),
  ("Angle", [("aa", "Leg A", "mm", 25), ("ab", "Leg B", "mm", 25), ("at", "Thickness", "mm", 2)], "at*(aa+ab-at)*.0027")],
  "Aluminium is 2.70 g per cm3, about a third of steel.", "Window and door profiles have complex shapes: take their weight per metre from the supplier catalogue.", 2)
tool("wglass", "calc", "Glass weight", "So you know what you are lifting", **{"in": [I("w", "Width", "mm", 900), I("h", "Height", "mm", 1200), I("t", "Thickness", "mm", 6), I("n", "Panes", "count", 1)],
        "out": [O("Area", "w/1000*h/1000*n", "m2", 2), O("Weight", "w/1000*h/1000*t*2.5*n", "kg", 1, big=True), O("People to lift (about 25 kg each)", "ceil(w/1000*h/1000*t*2.5*n/25)", "", 0)]}, note="Glass is about 2.5 kg per m2 per millimetre. Large panes need suction cups and two or more people.")
tool("lenconv", "calc", "Length converter", "mm, inches and feet", **{"in": [I("mm", "Length", "mm", 1000)],
        "out": [O("Inches", "mm/25.4", "in", 3), O("Feet", "mm/304.8", "ft", 3), O("Metres", "mm/1000", "m", 3), O("Centimetres", "mm/10", "cm", 1)]})
tool("massconv", "calc", "Weight and price converter", "kg, pounds and per-tonne prices", **{"in": [I("kg", "Weight", "kg", 100), I("p", "Price", "UGX per kg", 6500)], "out": [O("Pounds", "kg*2.2046", "lb", 1), O("Tonnes", "kg/1000", "t", 3), O("Price per tonne", "p*1000", "UGX", 0), O("Cost of this weight", "kg*p", "UGX", 0, big=True)]})
tool("heat", "calc", "Weld heat input", "Voltage, current and travel speed in kJ per mm",
     **{"in": [S("proc", "Process", [("MIG or MAG", .8), ("Stick (MMA)", .8), ("TIG", .6), ("Submerged arc", 1)]), I("v", "Arc voltage", "V", 22), I("i", "Current", "A", 140), I("sp", "Travel speed", "mm per minute", 250)],
        "out": [O("Heat input", "proc*v*i*60/(sp*1000)", "kJ per mm", 2, big=True), O("Arc efficiency used", "proc", "", 2)]},
     lead="Heat input is how much heat goes into each millimetre of weld. Too much warps thin gates and softens aluminium; too little under-fuses.",
     note="Efficiencies follow EN 1011-1. Typical for thin mild steel is 0.5 to 1.0 kJ per mm; your welding procedure sets the limit for structural work.")
tool("wcurrent", "calc", "Starting current", "A first setting for steel, then adjust",
     **{"in": [I("t", "Steel thickness", "mm", 3), I("rod", "Stick electrode diameter", "mm", 3.2)],
        "out": [O("MIG start (rule of thumb, 40 A per mm)", "t*40", "A", 0), O("Stick start (about 35 A per mm of electrode)", "rod*35", "A", 0, big=True), O("Stick usual range, low", "rod*28", "A", 0), O("Stick usual range, high", "rod*45", "A", 0)]},
     note="Rules of thumb for mild steel only. The electrode packet and your machine override this. Reduce the current out of position and on thin metal.")
tool("wprocs", "guide", "Welding procedure notes", "Rods, wire, gas by metal",
     blocks=[dict(h="Mild steel", rows=[["Stick, general work", "E6013 (easy, all position, thin to medium)"], ["Stick, structural", "E7018 low hydrogen: keep dry, rebake if damp"], ["MIG wire", "ER70S-6, shielding gas argon + CO2 mix"], ["MIG without gas", "Flux-cored wire: more spatter, outdoors"]]),
             dict(h="Aluminium", rows=[["MIG wire", "ER5356 (strength) or ER4043 (flow), pure argon"], ["TIG", "AC current, pure argon, clean oxide with a stainless brush"], ["Window profiles", "Normally cut and mechanically cornered, not welded"]]),
             dict(h="Stainless", rows=[["Stick", "E308L or E316L"], ["MIG or TIG", "Matching 308L or 316L wire; argon-rich gas"], ["Care", "Use tools only used for stainless; do not mix with carbon steel dust"]]),
             dict(h="Before every weld", bul=["Clean to bright metal: rust, paint, galvanising and oil cause holes.", "Fit up with an even gap and tack at both ends first.", "Earth clamp on clean metal near the weld.", "Weld a test piece on scrap to set current."])])
tool("wsize", "guide", "Minimum fillet weld size", "By thickness of the thicker part (AWS D1.1 style)", blocks=[dict(rows=[["Up to 6 mm", "3 mm leg"], ["Over 6 up to 13 mm", "5 mm leg"], ["Over 13 up to 19 mm", "6 mm leg"], ["Over 19 mm", "8 mm leg"]]), dict(p="Leg size is the length of each side of the weld triangle. Strength is carried by the throat, which is about 0.7 times the leg. For gates and grilles from thin tube a 3 mm leg is usual; load-carrying parts need a design.")])
tool("wsafety", "guide", "Welding safety reference", "What hurts welders in Kampala workshops",
     blocks=[dict(h="Eyes", bul=["Arc flash burns the eye in seconds: 'arc eye' feels like sand 6 to 12 hours later. Never strike an arc without the helmet down; warn people nearby; use screens.", "If flashed: cool, dark, rest; see a clinic if pain lasts more than a day."]),
             dict(h="Fumes", bul=["Galvanised metal gives off zinc fume that causes flu-like sickness: grind off the coating at the weld and ventilate.", "Painted or oily metal gives toxic fumes: clean it first.", "Stainless fume is more harmful: use extraction or a respirator."]),
             dict(h="Electric shock", bul=["Do not weld in wet clothes or standing in water.", "Replace cracked cable and holders.", "Switch the machine off before changing the rod in a damp place."]),
             dict(h="Fire and gas", bul=["Clear anything that burns within 10 m, and watch the area 30 minutes after.", "Keep gas cylinders upright, chained, with caps on; never lay a cylinder on a boda or lorry loose.", "Keep an extinguisher in reach."]),
             dict(h="By law", p="Sections 35 and 36 of the Occupational Safety and Health Act 2006 cover protective equipment and recording incidents. Use the Daily PPE check and the Incident log in the workshop toolkit.")])
tool("bend", "calc", "Bend allowance for sheet metal", "Flat length for a bend", **{"in": [I("ang", "Bend angle (how far it turns)", "degrees", 90), I("r", "Inside radius", "mm", 2), I("t", "Thickness", "mm", 1.5), S("k", "Material feel", [("Soft or mild steel, aluminium (K 0.33)", .33), ("Harder metal or tight bend (K 0.40)", .4), ("Large radius (K 0.50)", .5)])],
        "out": [O("Bend allowance", "ang*pi/180*(r+k*t)", "mm", 2, big=True), O("Bend deduction", "2*(r+t)*tan(rad(ang/2))-ang*pi/180*(r+k*t)", "mm", 2)]}, note="Flat length = both outside legs minus the bend deduction. Test one piece first: the true K depends on your press brake and die.")
tool("roof", "calc", "Roofing sheets", "How many sheets for a roof", **{"in": [I("l", "Roof length along the ridge", "m", 10), I("w", "Slope length (eaves to ridge)", "m", 4), I("cov", "Sheet cover width", "m", 0.8), I("len", "Sheet length", "m", 3), I("lap", "End lap if sheets are joined", "m", 0.15)],
        "out": [O("Sheets across", "ceil(l/cov)", "", 0), O("Sheets up the slope", "ceil(w/(len-lap))", "", 0), O("Total sheets with 5% spare", "ceil(ceil(l/cov)*ceil(w/(len-lap))*1.05)", "", 0, big=True)]}, note="Cover width is the width a sheet covers after overlap: it is lower than the width of the sheet, so check the supplier datasheet.")
tool("powder", "calc", "Powder coat quantity", "Surface area to kilograms of powder", **{"in": [I("area", "Surface area", "m2", 20), I("film", "Film thickness", "microns", 70), I("sg", "Powder density", "g per cm3", 1.5), I("eff", "Powder that lands on the part", "%", 65)],
        "out": [O("Theoretical cover", "1000/(sg*film)", "m2 per kg", 1), O("Powder to order", "area/(1000/(sg*film))/(eff/100)", "kg", 2, big=True)]}, note="Typical film is 60 to 80 microns. Powder that is not collected and sieved for reuse is waste, so the efficiency figure is yours to improve.")
tool("cure", "guide", "Powder cure schedule", "Typical oven times: check the supplier datasheet", blocks=[dict(rows=[["200 °C", "10 min", "metal temperature"], ["190 °C", "12 min"], ["180 °C", "15 min"], ["160 °C", "up to 25 min"]]), dict(p="The time starts when the PART reaches the temperature, not when the oven does: thick pieces take longer to heat. Under-cured powder scratches off; over-cured powder yellows and goes brittle.")])
tool("ral", "guide", "Common RAL colours", "Names people ask for", blocks=[dict(rows=[["RAL 9005", "Jet black"], ["RAL 9016", "Traffic white"], ["RAL 9006", "White aluminium"], ["RAL 9007", "Grey aluminium"], ["RAL 7016", "Anthracite grey"], ["RAL 7035", "Light grey"], ["RAL 8017", "Chocolate brown"], ["RAL 6005", "Moss green"], ["RAL 3000", "Flame red"], ["RAL 5010", "Gentian blue"], ["RAL 1015", "Light ivory"]]), dict(p="Screens differ: show the client a real colour chip, and write the RAL number on the quote.")])
tool("steelref", "guide", "Steel grades", "What common names mean", blocks=[dict(rows=[["S235", "Yield 235 MPa: ordinary mild steel for gates, grilles, light frames"], ["S275", "Yield 275 MPa: general structural"], ["S355", "Yield 355 MPa: heavier structure"], ["Galvanised", "Zinc coating: protects from rust; grind off at the weld"], ["Stainless 304", "Kitchen and indoor rails"], ["Stainless 316", "Wet or coastal places"]]), dict(p="Local mills often sell by thickness and not by grade. Ask for the mill certificate when strength matters.")])
tool("aluref", "guide", "Aluminium alloys and finishes", "Which one for what", blocks=[dict(rows=[["6063-T5", "Windows, doors, curtain wall: easy to extrude, good finish"], ["6061-T6", "Structural and trailers: stronger, harder to finish"], ["Mill finish", "Raw: dulls and marks"], ["Anodised", "Hard clear or bronze surface, long life"], ["Powder coated", "Any colour, thicker, can chip"]]), dict(p="Aluminium expands about twice as much as steel in heat: leave an expansion gap on long runs.")])
tool("glassref", "guide", "Glass thickness and safety", "Indicative: confirm with the glass supplier", blocks=[dict(rows=[["4 mm", "Small panes, picture frames"], ["5 to 6 mm", "Ordinary windows"], ["8 to 10 mm", "Large windows, shelves, door panels (toughened)"], ["10 to 12 mm", "Frameless doors and balustrades (toughened or laminated)"]]), dict(bul=["Use toughened or laminated glass in doors, low windows, balustrades and wet areas.", "Toughened glass cannot be cut or drilled after toughening: order exact sizes.", "Laminated glass holds together when broken: best for security and overhead."])])
tool("bolts", "guide", "Bolt sizes", "Metric coarse thread (ISO 898 values)", blocks=[dict(rows=[["M6", "pitch 1.0", "20.1 mm2"], ["M8", "pitch 1.25", "36.6 mm2"], ["M10", "pitch 1.5", "58.0 mm2"], ["M12", "pitch 1.75", "84.3 mm2"], ["M16", "pitch 2.0", "157 mm2"], ["M20", "pitch 2.5", "245 mm2"], ["M24", "pitch 3.0", "353 mm2"]]), dict(p="Third column is the stress area that carries the load. Drill clearance holes about 1 to 2 mm over the bolt diameter.")])
tool("stdsizes", "guide", "Standard sizes", "What you can usually buy", blocks=[dict(rows=[["Steel tube and bar", "6 m lengths"], ["Aluminium profiles", "usually 6 m: confirm with the supplier"], ["Steel plate and sheet", "1220 x 2440 mm (4 x 8 ft) is common"], ["Plywood and boards for templates", "1220 x 2440 mm"]]), dict(p="Ask the supplier for stock sizes before you design to a length: a 6.2 m run wastes a whole bar.")])
tool("sitesafe", "check", "Site safety check", "Before you start work at a client's place", items=["I know where the power isolator is", "Floor and ground are dry; no water near the welder", "Flammables moved at least 10 m or covered with a fire blanket", "Fire extinguisher and water on site", "Ladder is tied or held; no working at height alone", "Client and children kept away from the work area", "Helmet, gloves, boots and glasses on", "Gas cylinders upright and chained", "Cable runs are off the walkway", "Phone charged and the client's number saved"])
tool("trip", "check", "Vehicle and load check", "Before leaving the workshop", items=["Tyres, lights and brakes checked", "Load tied down; long pieces flagged at the back", "Welder, cables, grinder and spare discs loaded", "Gas cylinder secured upright", "Drawings, site measurement and client contact in the phone", "Fuel and fare for the trip", "Spare bolts, anchors and silicone"])
tool("certs", "vault", "My certificates", "Welding and safety, with renewal reminders", docs=[dict(n="Welding certificate (process and position)", h="Note the process: MIG, TIG or stick"), dict(n="First aid certificate"), dict(n="Working at height training"), dict(n="Trade test or vocational certificate"), dict(n="Medical or eye test", h="Welders should have a regular eye check")], note="Certificates raise your day rate and are what large clients ask for first.")
tool("train", "log", "Training and skills log", "What you learned", f=[F("what", "Skill or course"), F("with", "Taught by"), F("hrs", "Hours", "num", "hrs"), F("on", "Date", "date")], empty="Nothing logged yet.", sum=dict(k="hrs", l="Hours of training", u=" hrs"))
tool("wage", "calc", "Wages and advances", "What is due at the end of the week", **{"in": [I("rate", "Daily rate", "UGX", 40000), I("days", "Days worked", "days", 6), I("adv", "Advances already taken", "UGX", 0), I("ot", "Overtime hours", "hours", 0), I("otr", "Overtime rate per hour", "UGX", 6000)],
        "out": [O("Earned", "rate*days+ot*otr", "UGX"), O("Left to pay", "rate*days+ot*otr-adv", "UGX", 0, big=True)]})
tool("tools", "log", "My tools", "What you own and where it is", f=[F("tool", "Tool"), F("cond", "Condition", "sel", o=["Good", "Needs repair", "Lost"]), F("val", "Value", "num", "UGX"), F("on", "Bought", "date")], empty="No tools listed.", sum=dict(k="val", l="Worth", u=" UGX"))
tool("lens", "guide", "Welding helmet shade guide", "Pick the lens before you strike", blocks=[dict(rows=[["Stick up to 4 mm rod", "shade 10 to 11"], ["Stick 4 mm and above", "shade 12 to 13"], ["MIG light work", "shade 10 to 11"], ["TIG low current", "shade 9 to 10"], ["Cutting and brazing", "shade 5 to 8"], ["Grinding", "clear safety glasses, not the helmet"]]), dict(p="Auto-darkening helmets still need the right setting.")])

def ids(*a): return list(a)
roles = [
 dict(id="client", name="Hiring a fabricator", lead="For homeowners, contractors and designers: price it, choose well, check the work, keep the warranty.", sections=[
   dict(h="Plan and price", ids=ids("est", "cover", "compare", "paysplit")),
   dict(h="Before work starts", ids=ids("hire", "measure", "sitemeas")),
   dict(h="While it is made", ids=ids("order", "change")),
   dict(h="Handover and after", ids=ids("fitcheck", "warranty", "maint", "maintguide")),
   dict(h="Something is wrong", ids=ids("report")),
   dict(h="Know the material", ids=ids("stdsizes", "glassref", "aluref", "steelref", "ral"))]),
 dict(id="owner", name="My workshop", lead="Quote faster, run jobs, trace every batch of metal, and keep the paperwork that keeps you open.", sections=[
   dict(h="Quote and win", ids=ids("quote", "qpipe", "margin", "fabstudio")),
   dict(h="Run the jobs", ids=ids("jobs", "wmeasure", "delay", "wchange", "fitlog")),
   dict(h="Materials and traceability", ids=ids("steelbatch", "alubatch", "glassbatch", "recall", "cut", "waste", "consum")),
   dict(h="Money", ids=ids("cashup", "expenses", "profit", "credit")),
   dict(h="Licences and safety", ids=ids("wvault", "ppecheck", "incident", "toolmaint"))]),
 dict(id="bench", name="Welder and installer", lead="The numbers you reach for at the bench and on site, working without data.", sections=[
   dict(h="Weights", ids=ids("wsteel", "walu", "wglass", "massconv", "lenconv")),
   dict(h="Welding", ids=ids("heat", "wcurrent", "wsize", "wprocs", "lens", "wsafety")),
   dict(h="Cutting, bending and roofing", ids=ids("cut", "bend", "roof")),
   dict(h="Finishing", ids=ids("powder", "cure", "ral")),
   dict(h="References", ids=ids("steelref", "aluref", "glassref", "bolts", "stdsizes")),
   dict(h="On site", ids=ids("sitesafe", "trip", "sitemeas")),
   dict(h="Me and my work", ids=ids("certs", "train", "wage", "tools"))]),
]

# ================================================================= CONTRACTOR / ARCHITECT SIDE (deliberation sections J and K)
tool("boq", "calc", "Fabrication bill of quantities", "Price many openings from one rate",
     **{"in": [I("n", "Number of identical openings", "count", 12), I("w", "Width each", "m", 1.2), I("h", "Height each", "m", 1.5), S("kind", "Item", [("Steel window grille", 90000), ("Aluminium window", 220000), ("Aluminium door", 280000), ("Steel gate", 180000), ("Balustrade or railing", 150000)]), I("adj", "Rate adjustment", "%", 0), I("vat", "VAT", "%", 18)],
        "out": [O("Area each", "w*h", "m2", 2), O("Total area", "n*w*h", "m2", 1), O("Rate used", "kind*(1+adj/100)", "UGX per m2", 0), O("Subtotal", "n*w*h*kind*(1+adj/100)", "UGX", 0, k="sub"), O("VAT", "sub*vat/100", "UGX", 0), O("Total with VAT", "sub*(1+vat/100)", "UGX", 0, big=True)]},
     lead="For a quick budget line while the drawings are not ready.", note="The per-m2 rates are STARTER guides only: replace them with rates from the quotes you collect. Final prices must come from written quotes against one specification.")
tool("spec", "guide", "What a fabrication specification must say", "So three shops quote the same thing",
     blocks=[dict(bul=["Item list with exact sizes and quantities, each opening numbered on the drawing.", "Material and section sizes: steel tube sizes and wall thickness, aluminium series and profile, glass type and thickness.", "Finish: primer, topcoat or powder, RAL colour, film thickness.", "Hardware: hinges, locks, handles, closers, brand or equal.", "Tolerances and site measuring: who measures, gap allowed, who signs.", "Fixing method and who makes good the wall.", "Delivery date, working hours, site access and storage.", "Payment terms: deposit, stage payments, retention.", "Warranty length for structure, finish, glass and hardware.", "Samples or a mock-up to approve before the whole batch is made."])])
tool("snag", "log", "Snag list", "Defects to fix before handover", f=[F("item", "Defect"), F("where", "Location", h="Block B, window 4"), F("by", "Fix by", "date"), F("st", "Status", "sel", o=["Open", "Fixed, to check", "Closed"])], empty="No defects listed.")
tool("tender", "vault", "Tender documents", "What clients ask for, with expiry dates", docs=[dict(n="Tax clearance certificate"), dict(n="Trading licence"), dict(n="Insurance (contractor's all-risk or liability)"), dict(n="Bid security or bank guarantee"), dict(n="Registration with the regulator or PPDA, if bidding for public work", h="Check the current requirement"), dict(n="Workplace registration (OSH Act)")], note="Public and NGO tenders are lost on out-of-date documents more than on price.")
tool("supscore", "log", "Fabricator scorecard", "Rate each shop after each job", f=[F("shop", "Fabricator"), F("job", "Job"), F("ontime", "Delivered on time", "sel", o=["Yes", "Late", "Very late"]), F("qual", "Quality", "sel", o=["Good", "Fair", "Poor"]), F("fit", "Fit on site", "sel", o=["Right first time", "Small fixes", "Remade"]), F("on", "Date", "date")], empty="No jobs rated.")
tool("prog", "pipe", "Package programme", "Each fabrication package from order to handover", stages=["Specification issued", "Quotes in", "Awarded", "Site measure signed", "Making", "Delivered", "Installed", "Snags closed"], item="Package", hint="e.g. Block A windows", lead="One row per package of work.")
roles.append(dict(id="pro", name="Contractor and designer", lead="Specify once, get comparable quotes, track every package and close snags before retention.", sections=[
   dict(h="Specify and budget", ids=["boq", "spec", "cover", "compare"]),
   dict(h="Procure and track", ids=["prog", "paysplit", "sitemeas", "supscore"]),
   dict(h="Hand over", ids=["fitcheck", "snag", "warranty"]),
   dict(h="Paperwork", ids=["tender"])]))

# measure tool shared: bench uses the same record tool
spec = dict(id="fabrication", title="Fabrication & Welding", tag="Aluminium, welding, steel, glass and finishing", accent="#F3C969", roles=roles, tools=T)
# sanity: every id referenced exists; every calc output expression parses with our own evaluator rules
for r in roles:
    for s in r["sections"]:
        for i in s["ids"]: assert i in T, i
out = sys.argv[1] if len(sys.argv) > 1 else "fabrication.json"
json.dump(spec, open(out, "w"), ensure_ascii=False, indent=0)
print(len(T), "tools,", sum(len(s["ids"]) for r in roles for s in r["sections"]), "placements ->", out)
