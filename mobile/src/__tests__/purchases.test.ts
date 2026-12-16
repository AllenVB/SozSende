import type { PurchasesPackage } from 'react-native-purchases';
import { periodLabel } from '../lib/subscriptionText';

type PurchasesModule = typeof import('../lib/purchases');
type PurchasesMock = Record<'configure' | 'logIn' | 'purchasePackage' | 'restorePurchases', jest.Mock>;

const pkg = { identifier: 'monthly' } as unknown as PurchasesPackage;

function withKey(): { lib: PurchasesModule; native: PurchasesMock } {
  jest.doMock('../lib/publicConfig', () => ({
    publicConfig: { revenueCatIosKey: 'appl_test', sentryDsn: null, privacyUrl: null },
  }));
  let lib: PurchasesModule | undefined;
  let native: PurchasesMock | undefined;
  jest.isolateModules(() => {
    lib = jest.requireActual<PurchasesModule>('../lib/purchases');
    // A plain require returns the same root __mocks__ instance the library got in this registry.
    // eslint-disable-next-line @typescript-eslint/no-require-imports
    native = (require('react-native-purchases') as { default: PurchasesMock }).default;
  });
  return { lib: lib as PurchasesModule, native: native as PurchasesMock };
}

describe('purchases', () => {
  afterEach(() => {
    jest.dontMock('../lib/publicConfig');
    jest.clearAllMocks();
  });

  it('shouldStayOffWithoutTheSdkKey', async () => {
    let lib: PurchasesModule | undefined;
    jest.isolateModules(() => {
      lib = jest.requireActual<PurchasesModule>('../lib/purchases');
    });

    expect(lib?.purchasesEnabled).toBe(false);
    expect(await lib?.loadPackages('u1')).toEqual([]);
  });

  it('shouldConfigureOnceWithOurUserIdAndSwitchUsersWithLogIn', async () => {
    const { lib, native } = withKey();

    await lib.ensureConfigured('u1');
    await lib.ensureConfigured('u1');
    await lib.ensureConfigured('u2');

    expect(native.configure).toHaveBeenCalledTimes(1);
    expect(native.configure).toHaveBeenCalledWith({ apiKey: 'appl_test', appUserID: 'u1' });
    expect(native.logIn).toHaveBeenCalledWith('u2');
  });

  it('shouldReportCancelledPurchaseAsNotBought', async () => {
    const { lib, native } = withKey();
    native.purchasePackage.mockRejectedValueOnce({ userCancelled: true });

    expect(await lib.buy('u1', pkg)).toBe(false);
  });

  it('shouldRethrowRealPurchaseFailures', async () => {
    const { lib, native } = withKey();
    native.purchasePackage.mockRejectedValueOnce({ userCancelled: false, code: 'STORE_PROBLEM' });

    await expect(lib.buy('u1', pkg)).rejects.toEqual({ userCancelled: false, code: 'STORE_PROBLEM' });
  });
});

describe('periodLabel', () => {
  it('shouldNameCommonPeriodsInTurkish', () => {
    expect(periodLabel('P1M')).toBe('aylık');
    expect(periodLabel('P1Y')).toBe('yıllık');
    expect(periodLabel('P2D')).toBeNull();
    expect(periodLabel(null)).toBeNull();
  });
});
