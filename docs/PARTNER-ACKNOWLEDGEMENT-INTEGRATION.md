# Partner acknowledgement and API integration plan

Status: research-backed architecture proposal; no carrier integration credentials or contracts have been verified.

## Product rule

A TRAKUNA task is complete only after TRAKUNA has received and validated an acknowledgement from the relevant partner system. The following are never completion evidence:

- Opening a portal or partner app
- Copying or pasting a tracking number
- Submitting a form when no verifiable response is received
- Printing or downloading a label
- A local employee tapping a confirmation button

Keep separate events for (1) partner accepted/registered the operation and (2) carrier physically scanned/took custody of the parcel. They are different business events and must not be conflated.

## Current Beta path

1. The encrypted local queue retains the parcel while the user switches apps.
2. TRAKUNA copies one number on explicit user action and opens the official partner portal.
3. The parcel stays open. There is no API callback or proof of partner submission in this Beta.
4. A later API integration may move a parcel to a confirmed state only after validating provider-specific evidence.

Android background clipboard writes and UI scraping/accessibility automation are not used. Android clipboard access is user-triggered and the user remains in control.

## Provider feasibility matrix (public documentation checked 2026-12-10)

| Provider | Publicly documented capability | Important constraint / next validation |
| --- | --- | --- |
| GLS ShipIT | REST and SOAP services cover shipment processing, tracking, parcel-shop search and proof of delivery. Tracking responses include states such as DATA_RECEIVED, PICKUP, HUB, IN_DELIVERY, DELIVERED and CANCELLED. | Central endpoint and credentials are supplied by the GLS contact. Availability and contract conditions vary by country and relationship. Tracking documentation says queried shipments must exist in the backend; the older REST guide also says only parcels processed through end-of-day reporting are searchable. Confirm Austrian parcel-shop partner use case and exact acknowledgement event with GLS before implementing. |
| DPD | Developer portal offers web services for label printing, tracking and Pickup shop finder; a Tracking Push Service can send parcel status changes to an IT system. | Developer registration / partner access required. The public docs describe shipper/merchant integrations; they do not prove that a parcel-shop's incoming/outgoing counter operation is available to this app. Ask DPD Austria which partner API/event confirms the exact shop operation. |
| Hermes Austria | Business portal, webservice integration and individual full integration are publicly described. | Hermes says interfaces are made available in cooperation with shipping-software providers and full integration is individual. Request written API specification and partner contract scope. |
| UPS | REST APIs and OAuth 2.0 app credentials are documented; UPS FAQ says API credentials require a UPS.com login and shipper account number. | This is shipper-account integration, not evidence of a parcel-shop counter acknowledgement API. Confirm access and event semantics. |
| DHL | Public tracking APIs exist; DHL Unified Push supports selected business units/services, with coverage varying by product and country. | Must verify the Austrian service/product code and whether it covers the actual shop event. Do not treat generic tracking events as a shop handover receipt. |
| FedEx | Tracking API and webhook-based near-real-time tracking updates are documented. | Tracking webhooks are not automatically proof that a parcel-shop counter transaction was accepted. Confirm account entitlement and exact service/event. |

## Recommended architecture

- Keep provider-specific adapters behind a server-side boundary (e.g. authenticated backend functions). Never ship carrier API secrets in the Android APK or store partner passwords in TRAKUNA.
- Each adapter must have an explicit capability declaration: portal_handoff, create_shipment, lookup_status, push_events, shop_intake_ack, shop_dispatch_ack.
- Default every capability to disabled until the carrier has confirmed it in writing and credentials have been issued for this shop relationship.
- Persist the raw provider event in a restricted audit/event store; redact personal data and never log passwords, tokens or full tracking numbers.
- Verify webhook authenticity (signature/mTLS/provider mechanism), account/shop binding, event identity, timestamp, replay/idempotency and expected state transition before changing a task.
- Use idempotent event processing and retain the provider's external reference and normalized status.
- Treat missing, delayed, duplicate, malformed or contradictory events as PENDING_REVIEW, never as success.
- Keep carrier acceptance and physical custody scan as separate milestones.

## State model proposal

- READY_TO_COPY: not yet copied.
- CLIPBOARD_COPIED: local clipboard action recorded; no claim that the partner received it.
- AWAITING_PARTNER_ACK: operation may have been submitted, but no verified acknowledgement received.
- PARTNER_ACCEPTED: provider's authenticated response confirms the relevant operation was registered.
- CARRIER_ACCEPTED: provider confirms the parcel was physically scanned/accepted into its network, if this is the relevant business milestone.
- PARTNER_REJECTED: provider explicitly rejected the operation.
- PENDING_REVIEW: evidence is missing or contradictory.
- COMPLETED: only a provider-specific, policy-approved event for the actual TRAKUNA task may set this state.

The app's current Beta has only READY_TO_COPY and WAITING_FOR_PARTNER_CONFIRMATION; this proposal does not claim the other states are implemented.

## Acceptance criteria for a real adapter

1. Written carrier confirmation that the API and event apply to this Austrian parcel-shop relationship.
2. Test/sandbox credentials issued for the shop; no credentials pasted into source or chat.
3. Contract/API documentation identifies the exact accepted/received event and its meaning.
4. Positive test: valid authenticated event moves exactly one matching task to the correct milestone.
5. Negative tests: bad signature, wrong shop/account, wrong carrier, unknown parcel, duplicate/replayed event, stale event, invalid transition and provider outage never complete a task.
6. Restart/retry and concurrent-event tests preserve one consistent final state.
7. No manual completion override exists for production.
8. Physical test with the shop's real partner app/scanner before release.

## Public source references

- GLS ShipIT REST overview: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/index.html
- GLS tracking states and backend restrictions: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_tracking.html
- GLS Austria dispatch system / hosted API: https://gls-group.eu/AT/en/sending-parcel/shiping-information/dispatch-system/
- DPD IT integration and Tracking Push: https://www.dpd.com/at/de/support/it-anbindung-und-dpd-schnittstellen/
- DPD developer portal: https://www.dpd.com/at/de/entwickler-integration-in-ihre-versandloesung/
- Hermes Austria business integration: https://www.myhermes.at/geschaeftskunden/uebersicht/
- UPS API onboarding: https://developer.ups.com/get-started?loc=de_AT
- DHL Tracking Unified Push support matrix: https://support-developer.dhl.com/support/solutions/articles/47001224414-is-there-an-api-with-push-notifications-or-updates-for-tracking-shipments-
- FedEx webhook developer guide: https://developer.fedex.com/api/en-gm/guides/webhook-developer-guide.html
