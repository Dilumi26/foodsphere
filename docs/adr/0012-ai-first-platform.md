# 0012. Make FoodSphere an AI-first food delivery platform

- **Status:** Accepted
- **Date:** 2026-12-18

## Context
Many food delivery apps already exist in Sri Lanka, and the large ones have recommendations and search. A FoodSphere with the same features would not stand out, as a product or as a portfolio project. FoodSphere is also a learning project: both team members should learn modern AI engineering (LLMs, agents, embeddings, machine learning), not only microservices.

Until SRS v0.2, AI was a small part of the plan: a help chatbot and semantic search, left until Phase 7. Constraints:

- Two developers; the platform must still work as a normal delivery app.
- Laptops with 7.6 GB of RAM, on which the full stack already uses about 4 GB, so a local LLM does not fit (SRS Q7).
- No real customers, so there is no real data for training models.
- LLM calls cost money, and LLM output can be wrong.

## Decision
We will make AI the core of FoodSphere, aimed at Sri Lankan needs ("tell FoodSphere what you want; it handles the rest"), with six core AI features (SRS v0.3, section 3.10):

1. **AI ordering assistant** (FR-AI-07, 08): plain-language and Singlish requests; an LLM agent that calls the search, menu and cart APIs and proposes a cart.
2. **Menu digitiser** (FR-AI-09): a photo of a paper menu becomes a draft online menu.
3. **Smart food tags and food profile** (FR-AI-10, 11).
4. **Smart ETA** (FR-AI-05): a machine-learning model that uses weather and rush hour and explains delays.
5. **Review insights** (FR-AI-04): sentiment, summaries for customers, top complaints for owners.
6. **Smart recommendations** (FR-AI-03): history, food profile, time of day and weather.

The help chatbot (FR-AI-01) and semantic search (FR-AI-02, FR-SRC-06) stay. How we build them:

- **All AI runs in ai-service** (Python, FastAPI). Java services call it through its REST API or Kafka events and never depend on it to complete an order. The assistant calls the normal FoodSphere APIs through the gateway **as the signed-in customer**, so it can only do what the customer could do.
- **AI suggests; people decide** (BR-14 to BR-16). The AI never sets prices, fees, availability or order state; carts it proposes are re-checked by cart-service; nothing is ordered, paid for or published without a person confirming.
- **Hosted LLM API** with a daily spending cap and per-user rate limits (NFR-AI-03). A smaller, cheaper model for tagging and summaries; a stronger one for the assistant and digitiser. The provider and models are chosen in a separate ADR at the start of Phase 3.
- **One LLM client module** in ai-service wraps the provider, so changing provider or model is a configuration change; it records usage and cost per feature (FR-AI-13).
- **Fake LLM in tests and CI** (NFR-AI-02); evaluation sets with recorded scores for each AI feature (NFR-AI-01).
- **Simulated data** for machine learning (FR-AI-12): a simulator generates deliveries and orders for Kandy and Colombo. A model replaces a simple method only if it is measurably better (NFR-AI-06).
- **Graceful fallback** (NFR-AI-05): if AI fails or the cost cap is reached, customers use normal search and menus, and the ETA falls back to the formula.
- **Privacy** (NFR-AI-07): no names, phone numbers, emails or exact addresses are sent to the LLM provider.
- **AI starts in Phase 3**, not Phase 7: menu digitiser, food tags and semantic search in Phase 3; the simulator in Phase 5; the assistant and food profile in Phase 6; smart ETA, review insights and recommendations in Phase 7.
- **Both developers build AI**: each builds at least one LLM feature, one agent or tool-calling feature, one embeddings feature and one machine-learning model (PROGRESS.md).

## Consequences
- FoodSphere has a clear identity, and both developers learn LLMs, agents, embeddings and machine learning.
- ai-service becomes a major service, needed from Phase 3; its LLM provider ADR moves from Phase 7 to Phase 3.
- New costs: LLM API usage (limited by the cap) and the work of evaluation sets. Untested prompts are not accepted.
- AI output can be wrong. Confirmation steps, "AI-suggested" labels and the allergy notice (BR-17) limit the harm, but add screens to the UI.
- Models trained on simulated data show the method, not real-world accuracy; the README must say so.
- Prompt injection becomes a security risk for the assistant (NFR-AI-08); it is limited by giving the agent only a few tools that run with the customer's own permissions.
- More work overall: the six features are Should (v1.0), not Must, so the MVP can still be finished first.

## Alternatives considered
- **Keep AI small (chatbot and semantic search in Phase 7):** less work, but FoodSphere would be one more delivery app, and AI would be learned only at the very end, if time remains.
- **Many small AI features (10+):** more to show, but each would be shallow and untested; six features with evaluation sets are better than fifteen demos.
- **Local LLM (Ollama):** free per call, but needs more RAM than the laptops have next to the stack, and smaller local models are weaker at image input and tool calling. Can be revisited for deployment.
- **AI inside each Java service (Spring AI):** keeps AI close to the data, but spreads LLM keys, cost tracking and evaluation over ten services, and the team wants to learn the Python AI ecosystem.
- **Machine learning only, no LLMs:** cheaper and predictable, but cannot read menus, understand Singlish requests or summarise reviews.
