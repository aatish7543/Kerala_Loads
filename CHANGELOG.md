# Changelog

## 0.6.0
- Drivers can add return loads to a trip that is under way, over any route up to twice the shortest.
- Drivers away from home without a trip can take return loads, even at a loss, if that beats driving back empty.

## 0.5.1
- Loss-making trips are no longer suggested or accepted.
- Default rate for loads up to 3 t raised from 8 to 9.5 per tonne-km (new quotes only).
- Amounts show as whole rupees.

## 0.5.0
- Loads, trips and dispatcher API, with customer, driver and dispatcher screens.
- Database upgraded in place (V3, V4); existing accounts are kept and need to log in again.

## 0.4.0
- Customer, truck driver and dispatcher roles.

## 0.3.0
- Vercel deployment (frontend and private backend service), CI and documentation.

## 0.2.0
- Accounts: Spring Boot JWT backend and Nuxt frontend.

## 0.1.0
- Browser-only load-pooling planner demo and freight data.
