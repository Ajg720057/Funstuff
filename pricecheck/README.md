# PriceCheck

An Android app that compares grocery prices at stores near you. Search for an item, such as
**ham**, and see every ham product in this week's ads at Mariano's, Jewel-Osco, ALDI, Target and
other nearby stores, cheapest first, with the regular price where the store publishes it.

After a search, **Narrow it down** offers chips for the kinds of product found, such as
*Spiral*, *Half* or *Boneless* for ham, or *12 pack*, *2 liter* or *Diet* for Coke. Everything
shows at first; tap chips to keep just the item you want, or **All** to see everything again.
A size chip like *12 pack* only keeps ads that print the size, so an ad that just says
"Coca-Cola, Pepsi or Dr Pepper" drops out.

## Install on your phone

1. On your Android phone, open
   **https://github.com/Ajg720057/funstuff/releases/download/pricecheck-latest/PriceCheck.apk**
   (or the [`pricecheck-latest` release](https://github.com/Ajg720057/funstuff/releases/tag/pricecheck-latest)).
2. Open the downloaded file. If Android asks, allow your browser to install unknown apps.
3. Open **PriceCheck** and enter your ZIP code.

The APK is rebuilt by GitHub Actions each time anything in `pricecheck/` changes.

## Where the prices come from

| Store | Sale prices | Regular prices |
| --- | --- | --- |
| Mariano's | Weekly ad | Kroger's public product API (free key, see below) |
| Jewel-Osco | Weekly ad | Not published; save your own from the shelf tag |
| ALDI | Weekly ad | Not published; save your own from the shelf tag |
| Target | Weekly ad | Not published; save your own from the shelf tag |
| Meijer, Tony's, Costco and others | Weekly ad | Save your own |

- **Weekly ads** come from the search behind the Flipp weekly-ad app, for stores near your
  ZIP. It isn't an official, documented API, so it could change without notice. It needs no
  account.
- **Mariano's regular prices**: Mariano's is a Kroger company, and Kroger offers a free
  developer API with shelf and promo prices per store. Sign up at
  [developer.kroger.com](https://developer.kroger.com/), create an app in Production, then
  paste its Client ID and Client Secret into PriceCheck's Settings and tap
  **Find my Mariano's**.
- **Your saved prices**: Jewel-Osco and ALDI publish no price list anyone can use. Under each store
  in the results, tap **Add a regular price** to note what an item costs on the shelf; it shows up in
  later searches for that item.

## Build it yourself

Requires JDK 17+ and the Android SDK (platform 35).

```sh
cd pricecheck
./gradlew testDebugUnitTest assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

The release build is signed with the debug key so it installs without extra setup.

Each GitHub Actions build signs with a fresh debug key, so to install a newer build over an
older one, uninstall PriceCheck first (your saved prices and settings are lost when you do).
