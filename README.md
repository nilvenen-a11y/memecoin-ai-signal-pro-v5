# Memecoin AI Signal Pro v2.0

Read-only Bybit memecoin futures signal system with native Android client, dynamic meme candidate discovery, historical backtesting, dashboard and authenticated read-only API.

## New v2 modules
- `app/smart_discovery.py`: CoinGecko meme-token candidate discovery, Bybit instrument matching, explicit approval/deny lists.
- `app/backtest.py`: historical 5m candle downloader, multi-timeframe rule simulation, next-bar entries, SL/TP simulation, fee/slippage assumptions, CSV trades and JSON metrics.
- `config/backtest.yaml`: configurable fee, slippage and holding assumptions.
- Dashboard and Android app display the latest backtest summary.
- Read-only API adds `/backtests/latest` and `/universe`.

## Run scanner
```bash
python -m app.scanner
```

## Run 180-day backtest
```bash
python -m app.backtest --days 180
```
Or selected symbols:
```bash
python -m app.backtest --days 180 --symbols DOGEUSDT PEPEUSDT SHIBUSDT
```

## Important limitations
- Discovery refreshes on startup and every configured `refresh_hours` interval. CoinGecko category symbols are candidate labels only. Symbol collisions and stale classifications are possible. `require_manual_approval: true` means external candidates are cached but not automatically promoted into the scan list. Approve verified assets in `config/meme_universe.yaml`.
- Backtesting currently uses historical OHLCV price/volume rules. It does not reconstruct historical order-book depth, funding, or open-interest snapshots, so it must not be interpreted as a full derivatives-market simulation.
- Backtest score uses seven price/volume checks; live score uses the additional OI confirmation when available. Thus historical and live scores are not perfectly identical. This is disclosed rather than fabricating historical OI.
- Higher-timeframe bars are aligned to their close timestamps, incomplete 15m/1h buckets are discarded, and the signal is only evaluated after the 5m candle closes to avoid look-ahead. Backtest fills at the next candle open, includes configurable fees and slippage, assumes stop loss first when stop and target touch in the same candle, and uses a maximum holding period.
- TP1/TP2 are treated as full-position exits in separate independent candidate simulations; there is no partial take-profit portfolio accounting yet.
- Overlapping signals may be counted independently. Portfolio-level concurrency, margin and exposure constraints are future work.
- Funding payments are not included. Replace fee assumptions with the actual Bybit fee tier.
- Historical availability is limited by Bybit endpoint retention and pagination/rate limits. Validate downloaded date range and candle completeness.
- The 85 score is a heuristic threshold, not a calibrated probability. Evaluate out-of-sample and walk-forward performance before relying on it.
- No trade execution methods or order endpoints are included.

- Aggregate drawdown is a chronological trade-sequence statistic, not a portfolio-level drawdown: overlapping positions, capital allocation, margin and concurrent exposure are not modelled.
