// Jest stand-in for the native RevenueCat module; tests set behaviour per case.
const Purchases = {
  configure: jest.fn(),
  logIn: jest.fn().mockResolvedValue({}),
  getOfferings: jest.fn().mockResolvedValue({ current: null, all: {} }),
  purchasePackage: jest.fn().mockResolvedValue({}),
  restorePurchases: jest.fn().mockResolvedValue({}),
};

export default Purchases;
