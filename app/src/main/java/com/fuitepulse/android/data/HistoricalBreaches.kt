package com.fuitepulse.android.data

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Encyclopédie chronologique intégrée retraçant les grandes fuites de données
 * depuis les débuts de l'informatique (1971) jusqu'à 2026.
 * Complète les 1 060+ fuites vérifiées de Have I Been Pwned (2007–2026) et les 18 flux en direct.
 */
object HistoricalBreaches {

    private fun dateMs(iso: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            sdf.parse(iso)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun favicon(domain: String) = "https://www.google.com/s2/favicons?domain=$domain&sz=128"

    private fun milestone(
        id: String,
        dateIso: String,
        title: String,
        summary: String,
        article: String,
        domain: String,
        country: String,
        severity: BreachSeverity,
        affectedCount: Long?,
        dataClasses: List<String>,
        imageUrl: String? = null
    ): BreachItem {
        val ts = dateMs(dateIso)
        return BreachItem(
            id = "hist_$id",
            title = title,
            summary = summary,
            sourceId = "archives_histoire",
            sourceName = "Archives Historiques FuitePulse",
            sourceShortName = "Archives",
            sourceTier = "A",
            category = SourceCategory.HISTORY,
            severity = severity,
            publishedAtMillis = ts,
            breachDateMillis = ts,
            link = "https://$domain",
            imageUrl = imageUrl ?: favicon(domain),
            fallbackLogoUrl = favicon(domain),
            isLogoImage = imageUrl == null,
            affectedCount = affectedCount,
            dataClasses = dataClasses,
            countryOrTag = country,
            isDirectBreach = true,
            isVerified = true,
            isHistoricalMilestone = true,
            fullArticleBody = article,
            needsTranslation = false,
            isTranslated = false
        )
    }

    val all: List<BreachItem> by lazy {
        listOf(
            milestone(
                id = "1971_arpanet_creeper",
                dateIso = "1971-03-15",
                title = "1971 — Premières intrusions réseau et naissance du ver Creeper sur ARPANET",
                summary = "Aux débuts de l'informatique en réseau, le programme expérimental Creeper se propage sur les ordinateurs PDP-10 d'ARPANET, révélant la fragilité des systèmes centraux.",
                article = "En mars 1971, alors qu'Internet n'existe pas encore sous sa forme actuelle et que le réseau ARPANET ne relie qu'une vingtaine d'universités et centres de recherche américains, Bob Thomas (BBN Technologies) conçoit Creeper.\n\nCe programme auto-répliquant se déplace d'un ordinateur central DEC PDP-10 à un autre sous système TENEX en affichant le message : « I'm the creeper, catch me if you can ». Bien qu'expérimental et non destructeur, cet événement marque le point de départ historique de la sécurité informatique en réseau et démontre pour la première fois qu'un code peut accéder sans autorisation humaine à des systèmes distants.\n\nQuelques mois plus tard, le programme Reaper est créé pour traquer et effacer Creeper : c'est la naissance du tout premier antivirus de l'histoire.",
                domain = "darpa.mil",
                country = "États-Unis",
                severity = BreachSeverity.INFO,
                affectedCount = null,
                dataClasses = listOf("Accès systèmes ARPANET", "Terminaux PDP-10")
            ),
            milestone(
                id = "1973_equity_funding",
                dateIso = "1973-04-02",
                title = "1973 — Affaire Equity Funding : première fraude massive sur base de données informatisée",
                summary = "Plus de 64 000 faux dossiers d'assurance-vie sont manipulés et exfiltrés au cœur d'un ordinateur central IBM, inaugurant l'ère de la criminalité sur bases de données.",
                article = "Révélée en avril 1973 aux États-Unis, l'affaire Equity Funding Corporation of America est reconnue par les historiens de la cybersécurité comme la première fraude informatique d'envergure touchant des données personnelles à grande échelle.\n\nDes dirigeants et opérateurs ont exploité les systèmes centraux IBM de l'entreprise pour générer et manipuler plus de 64 000 polices d'assurance fictives représentant 2 milliards de dollars, tout en cachant les enregistrements aux auditeurs grâce à des programmes sur mesure.\n\nCette affaire provoque un électrochoc mondial dans le secteur bancaire et assurantiel, entraînant l'apparition des premiers audits de sécurité informatique et du contrôle d'accès aux bases de données.",
                domain = "sec.gov",
                country = "États-Unis",
                severity = BreachSeverity.MEDIUM,
                affectedCount = 64_000L,
                dataClasses = listOf("Dossiers d'assurance", "Données financières", "Identités")
            ),
            milestone(
                id = "1982_groupe_414s",
                dateIso = "1982-08-12",
                title = "1982 — Intrusion du groupe « 414s » au laboratoire de Los Alamos et Sloan-Kettering",
                summary = "Six jeunes pionniers de Milwaukee pénètrent plus de 60 systèmes informatiques sensibles, dont des bases médicales et nucléaires, via de simples modems téléphoniques.",
                article = "Entre 1982 et 1983, un groupe de six adolescents de Milwaukee baptisé « The 414s » (d'après l'indicatif téléphonique local) réussit à s'introduire dans plus de 60 systèmes informatiques à travers l'Amérique du Nord à l'aide de modems bas débit et de mots de passe par défaut.\n\nParmi les cibles compromises figurent le Memorial Sloan-Kettering Cancer Center (bases de dossiers patients), la Security Pacific National Bank et un système non classifié du laboratoire national de Los Alamos.\n\nL'affaire fait la une de Newsweek, inspire directement le Congrès américain et conduit à l'adoption en 1986 du Computer Fraud and Abuse Act (CFAA), première grande loi moderne contre les intrusions informatiques.",
                domain = "lanl.gov",
                country = "États-Unis",
                severity = BreachSeverity.HIGH,
                affectedCount = 6_000L,
                dataClasses = listOf("Dossiers médicaux", "Comptes bancaires", "Accès laboratoires")
            ),
            milestone(
                id = "1984_trw_credit",
                dateIso = "1984-06-21",
                title = "1984 — TRW Information Services : première fuite géante de 90 millions de dossiers de crédit",
                summary = "Un mot de passe dérobé dans un magasin Sears permet l'accès à la base de données de crédit de TRW (futur Experian), exposant 90 millions de consommateurs.",
                article = "En juin 1984 survient la toute première méga-fuite de données personnelles grand public de l'histoire informatique. Un mot de passe d'accès appartenant à un magasin Sears est dérobé puis diffusé sur des forums télématiques (BBS).\n\nCet identifiant donne un accès direct à la base nationale de TRW Information Services — qui deviendra plus tard Experian — contenant l'historique de crédit, les adresses, numéros de Sécurité sociale et informations financières de près de 90 millions d'Américains.\n\nPour la première fois, le grand public découvre que la centralisation numérique des données de consommation expose des dizaines de millions de personnes à l'usurpation d'identité.",
                domain = "experian.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 90_000_000L,
                dataClasses = listOf("Infos de crédit", "Numéros de Sécurité sociale", "Adresses postales", "Données financières")
            ),
            milestone(
                id = "1986_cuckoos_egg",
                dateIso = "1986-08-22",
                title = "1986 — Affaire du « Coucou » (Lawrence Berkeley Lab) : espionnage de réseaux militaires",
                summary = "Une erreur de comptabilité de 75 cents permet à Clifford Stoll de démasquer une infiltration de dizaines de bases militaires américaines menée depuis l'Allemagne.",
                article = "En août 1986, l'astronome et administrateur système Clifford Stoll repère une anomalie de facturation de seulement 75 cents sur un ordinateur du Lawrence Berkeley National Laboratory en Californie.\n\nEn traquant patiemment l'intrus pendant dix mois à l'aide de pièges (« pots de miel »), il découvre que le pirate allemand Markus Hess pénètre des centaines de systèmes américains (bases de l'US Army, Pentagone, MIT) pour exfiltrer des documents techniques et les revendre au KGB.\n\nL'enquête, racontée dans l'ouvrage culte « The Cuckoo's Egg », pose les fondations modernes de la détection d'intrusion et de la réponse à incident.",
                domain = "lbl.gov",
                country = "États-Unis",
                severity = BreachSeverity.HIGH,
                affectedCount = 400L,
                dataClasses = listOf("Documents militaires", "Mots de passe Unix", "Accès réseaux défense")
            ),
            milestone(
                id = "1988_morris_worm",
                dateIso = "1988-11-02",
                title = "1988 — Ver Morris : première panne mondiale d'Internet et création du premier CERT",
                summary = "Le ver informatique lancé par Robert Tappan Morris paralyse environ 6 000 serveurs, soit près de 10 % d'Internet à l'époque, en exploitant des failles Unix.",
                article = "Le 2 novembre 1988, Robert Tappan Morris, étudiant à Cornell, libère un ver informatique destiné à mesurer la taille d'Internet en exploitant des failles dans Sendmail, Finger et les mots de passe faibles de systèmes Unix.\n\nUn bogue dans son mécanisme de réplication transforme le programme en attaque par déni de service involontaire : en moins de 24 heures, près de 6 000 machines critiques (universités, NASA, centres militaires) sont saturées, représentant environ 10 % de l'ensemble du réseau mondial.\n\nEn réaction immédiate à cette crise, la DARPA fonde le tout premier CERT (Computer Emergency Response Team), modèle dont s'inspirera plus tard le CERT-FR en France.",
                domain = "cert.org",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 6_000L,
                dataClasses = listOf("Mots de passe Unix", "Serveurs ARPANET", "Services de messagerie")
            ),
            milestone(
                id = "1994_citibank_levin",
                dateIso = "1994-06-30",
                title = "1994 — Piratage de Citibank : premier braquage bancaire informatique international",
                summary = "Un groupe mené depuis Saint-Pétersbourg s'introduit dans le système de virements de Citibank et détourne plus de 10 millions de dollars sur des comptes clients.",
                article = "À l'été 1994, Vladimir Levin et ses complices réussissent à pénétrer le système de gestion de trésorerie de Citibank depuis la Russie en utilisant des identifiants clients volés.\n\nIls initient une quarantaine de transferts frauduleux totalisant plus de 10 millions de dollars vers des comptes situés en Finlande, aux États-Unis, aux Pays-Bas, en Allemagne et en Israël. Bien que la majorité des fonds ait pu être récupérée, l'événement démontre la vulnérabilité des réseaux bancaires mondiaux face aux intrusions distantes et accélère l'adoption de l'authentification forte dans la finance.",
                domain = "citi.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 40L,
                dataClasses = listOf("Identifiants bancaires", "Transactions financières", "Comptes d'entreprises")
            ),
            milestone(
                id = "1995_mitnick_sources",
                dateIso = "1995-02-15",
                title = "1995 — Intrusions de Kevin Mitnick : vol de codes sources chez Motorola, Nokia, Sun et DEC",
                summary = "Par ingénierie sociale et piratage télécom, Kevin Mitnick exfiltre les codes sources propriétaires de géants de l'informatique et des télécommunications.",
                article = "Arrêté par le FBI le 15 février 1995 après une traque très médiatisée, Kevin Mitnick a marqué les années 1990 en démontrant que le maillon le plus vulnérable d'un système informatique reste souvent le facteur humain.\n\nEn combinant ingénierie sociale par téléphone et exploitation réseau, il accède aux réseaux internes de Digital Equipment Corporation (DEC), Sun Microsystems, Motorola, Nokia et Fujitsu, dérobant des codes sources logiciels, des manuels internes et des milliers de numéros de cartes bancaires de clients de Netcom.",
                domain = "motorola.com",
                country = "États-Unis",
                severity = BreachSeverity.HIGH,
                affectedCount = 20_000L,
                dataClasses = listOf("Codes sources", "Cartes bancaires", "Identifiants internes")
            ),
            milestone(
                id = "1999_hotmail_breach",
                dateIso = "1999-08-30",
                title = "1999 — Faille critique Microsoft Hotmail : accès libre à 40 millions de boîtes e-mail",
                summary = "Une vulnérabilité de validation permet à n'importe qui de consulter les messages privés de 40 millions d'utilisateurs Hotmail sans connaître leur mot de passe.",
                article = "Le 30 août 1999, un groupe suédois baptisé Hackers Unite publie une URL spéciale permettant de se connecter à n'importe quel compte Microsoft Hotmail simplement en saisissant le nom d'utilisateur, sans aucun mot de passe.\n\nPendant plusieurs heures avant que Microsoft ne coupe le service pour déployer un correctif d'urgence, les 40 millions de boîtes de messagerie du plus grand webmail mondial sont exposées. Cet incident est l'un des premiers scandales mondiaux liés à la sécurité des services cloud grand public.",
                domain = "outlook.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 40_000_000L,
                dataClasses = listOf("Messages e-mail", "Adresses e-mail", "Comptes webmail")
            ),
            milestone(
                id = "2000_cd_universe",
                dateIso = "2000-01-09",
                title = "2000 — CD Universe : extorsion et fuite de 300 000 cartes bancaires en ligne",
                summary = "Premier grand cas de cyberextorsion e-commerce : un pirate publie des dizaines de milliers de cartes bancaires après le refus de rançon du site marchand.",
                article = "En janvier 2000, un pirate connu sous le pseudonyme « Maxus » s'introduit dans les serveurs du site marchand CD Universe et dérobe 300 000 numéros de cartes bancaires.\n\nIl réclame une rançon de 100 000 dollars à l'entreprise ; devant son refus, il met en ligne un site publiant librement des dizaines de milliers de coordonnées bancaires clients. C'est l'un des tout premiers épisodes modernes d'extorsion publique de données volées sur Internet.",
                domain = "cduniverse.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 300_000L,
                dataClasses = listOf("Cartes bancaires", "Noms & Prénoms", "Adresses postales")
            ),
            milestone(
                id = "2004_aol_emails",
                dateIso = "2004-06-23",
                title = "2004 — Fuite AOL : 92 millions d'adresses clients volées et revendues",
                summary = "Un ingénieur logiciel d'America Online dérobe et vend à des spammeurs l'ensemble de la base de 92 millions d'abonnés du fournisseur d'accès.",
                article = "En juin 2004, un employé d'AOL, Jason Smathers, est arrêté après avoir utilisé l'accès d'un collègue pour extraire la liste quasi complète des 92 millions d'abonnés du géant américain et la revendre pour 28 000 dollars à un réseau de spam.\n\nCet événement démontre l'ampleur des menaces internes (« insider threats ») lorsque les accès aux bases de données clients ne sont ni cloisonnés ni journalisés.",
                domain = "aol.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 92_000_000L,
                dataClasses = listOf("Adresses e-mail", "Identifiants", "Données clients")
            ),
            milestone(
                id = "2005_cardsystems",
                dateIso = "2005-06-17",
                title = "2005 — CardSystems Solutions : 40 millions de cartes bancaires compromises",
                summary = "Un programme malveillant installé sur le réseau du prestataire de paiement expose 40 millions de cartes Visa et MasterCard, entraînant la faillite de l'entreprise.",
                article = "Révélée en juin 2005, l'intrusion chez le processeur de paiements CardSystems Solutions expose 40 millions de cartes bancaires (dont 263 000 directement exfiltrées). L'entreprise conservait illégalement des données magnétiques complètes à des fins de débogage, en violation des règles des réseaux bancaires.\n\nVisa et American Express résilient leurs contrats, provoquant la disparition de l'entreprise et accélérant l'imposition mondiale de la norme de sécurité bancaire PCI-DSS.",
                domain = "mastercard.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 40_000_000L,
                dataClasses = listOf("Cartes bancaires", "Données pistes magnétiques", "Noms & Prénoms")
            ),
            milestone(
                id = "2006_us_va_laptop",
                dateIso = "2006-05-03",
                title = "2006 — Ministère des Anciens Combattants US : 26,5 millions de dossiers sur un portable volé",
                summary = "Le cambriolage du domicile d'un analyste entraîne la disparition d'un ordinateur non chiffré contenant les identités de 26,5 millions de vétérans et militaires.",
                article = "Le 3 mai 2006, un ordinateur portable et un disque dur externe non chiffrés sont volés au domicile d'un employé du Department of Veterans Affairs (VA) aux États-Unis.\n\nLes supports contiennent les noms, dates de naissance et numéros de Sécurité sociale de 26,5 millions d'anciens combattants et de militaires actifs. L'équipement est finalement retrouvé un mois plus tard par le FBI, mais le scandale impose le chiffrement obligatoire des postes mobiles dans les administrations publiques.",
                domain = "va.gov",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 26_500_000L,
                dataClasses = listOf("Noms & Prénoms", "Dates de naissance", "Numéros de Sécurité sociale")
            ),
            milestone(
                id = "2007_tjx_companies",
                dateIso = "2007-01-17",
                title = "2007 — TJX Companies : 94 millions de cartes bancaires interceptées via le Wi-Fi",
                summary = "Un réseau de cybercriminels intercepte le Wi-Fi mal sécurisé (WEP) de magasins TJ Maxx et s'infiltre durant 18 mois pour voler 94 millions de cartes.",
                article = "Annoncée en janvier 2007, la compromission du géant américain de la distribution TJX Companies (TJ Maxx, Marshalls) constitue la plus grande fuite financière des années 2000.\n\nLes attaquants, dirigés par Albert Gonzalez, ont utilisé des antennes directionnelles depuis un parking pour casser le chiffrement Wi-Fi WEP d'un magasin, avant de remonter jusqu'aux serveurs centraux et d'y installer des logiciels espions pendant plus d'un an et demi. Coût total estimé : plus de 250 millions de dollars.",
                domain = "tjx.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 94_000_000L,
                dataClasses = listOf("Cartes bancaires", "Permis de conduire", "Données clients")
            ),
            milestone(
                id = "2008_heartland",
                dateIso = "2008-05-01",
                title = "2008 — Heartland Payment Systems : 134 millions de cartes bancaires volées par injection SQL",
                summary = "Une simple injection SQL sur le site de Heartland permet l'installation d'un renifleur réseau capturant 134 millions de numéros de cartes bancaires.",
                article = "Démarrée en mai 2008 et révélée en janvier 2009, l'attaque contre Heartland Payment Systems — l'un des plus gros processeurs de paiements aux États-Unis — compromet 134 millions de cartes de crédit et de débit.\n\nLes pirates exploitent une faille d'injection SQL pour s'introduire sur le réseau de paiement et capturer les transactions en transit. L'affaire aboutit à 145 millions de dollars d'indemnisations et à la condamnation à 20 ans de prison d'Albert Gonzalez.",
                domain = "heartland.us",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 134_000_000L,
                dataClasses = listOf("Cartes bancaires", "Transactions financières")
            ),
            milestone(
                id = "2011_sony_psn",
                dateIso = "2011-04-17",
                title = "2011 — Sony PlayStation Network : 77 millions de comptes compromis et 23 jours de panne",
                summary = "Une intrusion majeure dans l'infrastructure Sony expose les données personnelles de 77 millions de joueurs PlayStation à travers le monde.",
                article = "Entre le 17 et le 19 avril 2011, des attaquants pénètrent l'infrastructure du PlayStation Network (PSN) et de Qriocity, obligeant Sony à couper intégralement son service en ligne pendant 23 jours.\n\nLes noms, adresses postales, e-mails, dates de naissance, identifiants et mots de passe de 77 millions de comptes sont compromis, entraînant un coût estimé à plus de 170 millions de dollars et une refonte complète de la cybersécurité chez Sony.",
                domain = "playstation.com",
                country = "Japon",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 77_000_000L,
                dataClasses = listOf("Adresses e-mail", "Mots de passe", "Noms & Prénoms", "Adresses postales", "Dates de naissance")
            ),
            milestone(
                id = "2013_yahoo_3b",
                dateIso = "2013-08-01",
                title = "2013 — Méga-fuite Yahoo! : 3 milliards de comptes compromis (record absolu de l'histoire)",
                summary = "L'intégralité des 3 milliards de comptes Yahoo! est exfiltrée en août 2013, une fuite historique qui ne sera pleinement reconnue que quatre ans plus tard.",
                article = "Survenue en août 2013 mais seulement dévoilée par étapes entre 2016 et octobre 2017 lors du rachat par Verizon, la fuite de données de Yahoo! demeure la plus importante jamais enregistrée pour une seule entreprise, touchant les 3 milliards de comptes utilisateurs existants.\n\nLes données volées incluent les noms, adresses e-mail, numéros de téléphone, dates de naissance, empreintes de mots de passe (en MD5 vulnérable) ainsi que des questions et réponses de sécurité. Le prix d'acquisition de Yahoo! par Verizon est réduit de 350 millions de dollars suite à cette révélation.",
                domain = "yahoo.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 3_000_000_000L,
                dataClasses = listOf("Adresses e-mail", "Mots de passe", "Numéros de téléphone", "Dates de naissance", "Questions de sécurité")
            ),
            milestone(
                id = "2014_orange_france",
                dateIso = "2014-04-18",
                title = "2014 — Fuite Orange France : 1,3 million de clients et prospects exposés",
                summary = "Une faille sur la plateforme d'envoi de campagnes marketing d'Orange France permet l'extraction de données personnelles de 1,3 million de personnes.",
                article = "En avril 2014, après une première alerte en janvier (800 000 clients), l'opérateur Orange annonce une seconde intrusion ciblant sa plateforme technique d'envoi d'e-mails et de SMS marketing.\n\nLes noms, prénoms, adresses e-mail, numéros de téléphone fixe et mobile ainsi que les dates de naissance d'environ 1,3 million de clients et prospects français sont exfiltrés, déclenchant une vague de campagnes de phishing ciblées en France.",
                domain = "orange.fr",
                country = "France",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 1_300_000L,
                dataClasses = listOf("Noms & Prénoms", "Adresses e-mail", "Numéros de téléphone", "Dates de naissance")
            ),
            milestone(
                id = "2017_equifax",
                dateIso = "2017-05-13",
                title = "2017 — Equifax : 147,9 millions de dossiers financiers exposés via Apache Struts",
                summary = "Un correctif non appliqué sur Apache Struts permet l'exfiltration durant 76 jours des données d'identité et financières de près de la moitié de la population américaine.",
                article = "Entre mai et juillet 2017, des attaquants exploitent une vulnérabilité critique connue (CVE-2017-5638) dans le composant Apache Struts du portail de réclamation d'Equifax, dont le correctif était pourtant disponible depuis deux mois.\n\nLes noms, dates de naissance, numéros de Sécurité sociale, adresses, permis de conduire et numéros de cartes bancaires de 147,9 millions de personnes sont dérobés. L'affaire débouche sur un accord record dépassant 575 millions de dollars.",
                domain = "equifax.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 147_900_000L,
                dataClasses = listOf("Numéros de Sécurité sociale", "Dates de naissance", "Adresses postales", "Permis de conduire", "Cartes bancaires")
            ),
            milestone(
                id = "2018_marriott_starwood",
                dateIso = "2018-09-08",
                title = "2018 — Marriott / Starwood : 500 millions de dossiers de voyageurs et passeports compromis",
                summary = "Présents dans le système de réservation Starwood depuis 2014, des pirates exfiltrent les séjours, coordonnées et numéros de passeport de centaines de millions de clients.",
                article = "En novembre 2018, le groupe hôtelier Marriott révèle que la base de réservations de sa filiale Starwood était infiltrée depuis 2014 sans avoir été détectée.\n\nLes informations de jusqu'à 500 millions de clients (dont environ 327 millions avec combinaisons de nom, adresse, téléphone, e-mail, numéro de passeport, date de naissance et historique de séjours) sont compromises. L'autorité britannique (ICO) inflige une amende majeure au titre du RGPD.",
                domain = "marriott.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 500_000_000L,
                dataClasses = listOf("Numéros de passeport", "Noms & Prénoms", "Adresses e-mail", "Cartes bancaires", "Voyages")
            ),
            milestone(
                id = "2020_solarwinds",
                dateIso = "2020-12-13",
                title = "2020 — SolarWinds Orion : attaque mondiale sur la chaîne d'approvisionnement logicielle",
                summary = "Une mise à jour logicielle légitime signée numériquement est piégée par un groupe étatique, compromettant des agences gouvernementales et grandes entreprises mondiales.",
                article = "Découverte en décembre 2020 par FireEye, la compromission de la plateforme d'administration réseau SolarWinds Orion marque un tournant majeur dans l'histoire de la cybersécurité.\n\nDes attaquants introduisent une porte dérobée baptisée SUNBURST directement dans le processus de compilation officiel de SolarWinds. Près de 18 000 organisations téléchargent la mise à jour piégée, permettant l'espionnage ciblé de ministères américains (Trésor, Commerce, Sécurité intérieure) et de géants technologiques.",
                domain = "solarwinds.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 18_000L,
                dataClasses = listOf("Réseaux gouvernementaux", "Messageries internes", "Codes sources")
            ),
            milestone(
                id = "2021_dedalus_france",
                dateIso = "2021-02-23",
                title = "2021 — Dedalus Biologie (France) : fuite de 491 000 dossiers médicaux français",
                summary = "Un fichier contenant les analyses biologiques, groupes sanguins, traitements et numéros de Sécurité sociale de près de 500 000 patients français circule en ligne.",
                article = "En février 2021, un fichier texte massif contenant les données médicales de 491 840 patients issus d'une trentaine de laboratoires de biologie médicale français est diffusé sur des forums.\n\nLes informations exposées sont d'une sensibilité extrême : noms, prénoms, numéros de Sécurité sociale, médecins traitants, pathologies, grossesses, sérologies VIH et traitements médicamenteux. La CNIL sanctionne par la suite le prestataire logiciel Dedalus Biologie d'une amende de 1,5 million d'euros.",
                domain = "dedalus.com",
                country = "France",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 491_840L,
                dataClasses = listOf("Données de santé", "Numéros de Sécurité sociale", "Noms & Prénoms", "Adresses postales", "Numéros de téléphone")
            ),
            milestone(
                id = "2023_moveit",
                dateIso = "2023-05-31",
                title = "2023 — Campagne mondiale MOVEit Transfer : plus de 2 700 organisations et 95 millions de victimes",
                summary = "Le groupe rançongiciel Cl0p exploite une faille zero-day dans le logiciel de transfert de fichiers MOVEit, déclenchant une vague planétaire d'exfiltrations.",
                article = "Fin mai 2023, le groupe cybercriminel Cl0p exploite massivement une vulnérabilité critique inconnue (CVE-2023-34362) dans le logiciel MOVEit Transfer de Progress Software.\n\nContrairement aux rançongiciels classiques qui chiffrent les serveurs, les attaquants automatisent l'exfiltration silencieuse des fichiers de plus de 2 700 organisations publiques et privées (BBC, British Airways, Shell, ministères américains, banques, assurances), exposant les données personnelles de plus de 95 millions de personnes à travers le monde.",
                domain = "progress.com",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 95_000_000L,
                dataClasses = listOf("Pièces d'identité", "Numéros de Sécurité sociale", "Données RH", "IBAN / Comptes bancaires")
            ),
            milestone(
                id = "2023_pole_emploi_majorel",
                dateIso = "2023-08-23",
                title = "2023 — Pôle Emploi / Majorel (France) : 10 millions de demandeurs d'emploi touchés",
                summary = "La cyberattaque visant le prestataire Majorel expose les noms, prénoms et statuts de jusqu'à 10 millions d'inscrits à Pôle Emploi.",
                article = "En août 2023, Pôle Emploi informe que l'un de ses prestataires chargés de la numérisation documentaire, Majorel, a subi une cyberattaque par rançongiciel entraînant la fuite des données de personnes inscrites jusqu'en février 2022.\n\nEnviron 10 millions de personnes sont concernées par l'exposition de leurs noms, prénoms et statuts de demandeur d'emploi, ouvrant la voie à de nombreuses campagnes d'hameçonnage usurpant l'organisme public.",
                domain = "francetravail.fr",
                country = "France",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 10_000_000L,
                dataClasses = listOf("Noms & Prénoms", "Statuts administratifs", "Numéros de Sécurité sociale")
            ),
            milestone(
                id = "2024_viamedis_almerys",
                dateIso = "2024-02-07",
                title = "2024 — Viamedis & Almerys (France) : 33 millions d'assurés français exposés",
                summary = "Deux opérateurs majeurs du tiers payant des complémentaires santé subissent une intrusion touchant près d'un Français sur deux.",
                article = "Début février 2024, les opérateurs de tiers payant Viamedis et Almerys confirment avoir subi une cyberattaque ciblant des comptes de professionnels de santé.\n\nSelon la CNIL, plus de 33 millions de personnes en France sont concernées : état civil, dates de naissance, numéros de Sécurité sociale, noms des mutuelles et garanties ouvertes. Bien que les coordonnées bancaires et données médicales détaillées ne figurent pas dans la fuite, cet incident constitue l'une des plus vastes violations de données personnelles jamais enregistrées en France.",
                domain = "cnil.fr",
                country = "France",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 33_000_000L,
                dataClasses = listOf("Noms & Prénoms", "Dates de naissance", "Numéros de Sécurité sociale", "Assurance santé")
            ),
            milestone(
                id = "2024_france_travail",
                dateIso = "2024-03-13",
                title = "2024 — France Travail : 43 millions de dossiers sur 20 ans compromis",
                summary = "Une intrusion visant les bases de France Travail (ex-Pôle Emploi) expose les informations personnelles de 43 millions d'usagers inscrits sur vingt années.",
                article = "Le 13 mars 2024, France Travail et la CNIL annoncent une violation de données d'une ampleur exceptionnelle touchant potentiellement jusqu'à 43 millions de personnes inscrites au cours des vingt dernières années.\n\nLes données compromises comprennent les noms et prénoms, dates et lieux de naissance, numéros de Sécurité sociale, identifiants France Travail, adresses e-mail, adresses postales et numéros de téléphone. Les mots de passe et coordonnées bancaires n'ont pas été affectés, mais le risque d'usurpation d'identité et d'arnaques au faux conseiller bancaire a fortement augmenté.",
                domain = "francetravail.fr",
                country = "France",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 43_000_000L,
                dataClasses = listOf("Noms & Prénoms", "Numéros de Sécurité sociale", "Adresses e-mail", "Adresses postales", "Numéros de téléphone", "Dates de naissance")
            ),
            milestone(
                id = "2024_free_france",
                dateIso = "2024-10-25",
                title = "2024 — Free (France) : 19,2 millions d'abonnés et 5,1 millions d'IBAN volés",
                summary = "Un attaquant s'introduit dans un outil de gestion interne de Free et met en vente les dossiers de 19,2 millions de clients fixes et mobiles, incluant 5,1 millions d'IBAN.",
                article = "En octobre 2024, l'opérateur français Free confirme avoir été victime d'une cyberattaque ciblant un outil interne de gestion de sa base abonnés.\n\nLes données exfiltrées concernent 19,2 millions d'abonnés (noms, prénoms, adresses e-mail, adresses postales, dates et lieux de naissance, numéros de téléphone, identifiants abonnés et caractéristiques des contrats) ainsi que 5,11 millions d'IBAN pour les abonnés Freebox. La CNIL rappelle à cette occasion les réflexes de vigilance face aux prélèvements SEPA non autorisés et aux appels frauduleux.",
                domain = "free.fr",
                country = "France",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 19_200_000L,
                dataClasses = listOf("IBAN / Comptes bancaires", "Noms & Prénoms", "Adresses e-mail", "Adresses postales", "Numéros de téléphone", "Dates de naissance")
            ),
            milestone(
                id = "2024_national_public_data",
                dateIso = "2024-08-15",
                title = "2024 — National Public Data : 2,9 milliards de lignes personnelles publiées sur le dark web",
                summary = "Un courtier en données américain se fait dérober une archive géante contenant des centaines de millions d'identités, adresses et numéros de Sécurité sociale.",
                article = "En août 2024, une base de 2,9 milliards d'enregistrements (environ 277 Go) provenant du courtier en données américain National Public Data est publiée gratuitement sur un forum cybercriminel.\n\nL'archive regroupe des décennies d'historiques d'adresses, noms complets, dates de naissance et numéros de Sécurité sociale couvrant des centaines de millions de personnes aux États-Unis, au Canada et au Royaume-Uni, conduisant l'entreprise à déposer le bilan quelques semaines plus tard.",
                domain = "ftc.gov",
                country = "États-Unis",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 272_000_000L,
                dataClasses = listOf("Numéros de Sécurité sociale", "Noms & Prénoms", "Adresses postales", "Dates de naissance")
            ),
            milestone(
                id = "2025_vague_infostealers",
                dateIso = "2025-06-18",
                title = "2025 — Méga-compilation d'infostealers : des milliards d'identifiants collectés dans le monde",
                summary = "Les chercheurs en cybersécurité recensent une compilation record de bases issues de logiciels voleurs d'identifiants (infostealers) ciblant les navigateurs et services cloud.",
                article = "Au cours de l'année 2025, la menace des logiciels espions de type « infostealer » (Lumma, RedLine, Vidar, StealC) devient la première cause mondiale de compromission de comptes personnels et professionnels.\n\nDes chercheurs identifient en juin 2025 l'agrégation de dizaines de jeux de données exposés totalisant plusieurs milliards de paires URL/identifiant/mot de passe et cookies de session volés directement sur les ordinateurs des victimes, touchant l'ensemble des grands services numériques, réseaux sociaux, banques et plateformes gouvernementales.",
                domain = "cert.ssi.gouv.fr",
                country = "Mondial",
                severity = BreachSeverity.CRITICAL,
                affectedCount = 1_000_000_000L,
                dataClasses = listOf("Identifiants", "Mots de passe", "Jetons d'authentification", "Historiques de navigation")
            )
        )
    }
}
